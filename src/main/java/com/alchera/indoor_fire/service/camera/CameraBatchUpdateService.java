package com.alchera.indoor_fire.service.camera;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class CameraBatchUpdateService {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // CameraSchedulerService 와 동일한 설정값을 공유. application.properties 의 camera.inactive.threshold.minutes 가 단일 진실의 원천.
    @Value("${camera.inactive.threshold.minutes:1440}")
    private int inactiveThresholdMinutes;

    @Transactional
    public int batchUpdateCameraLastProcessedAt(Map<UUID, LocalDateTime> cameraProcessedTimes) {
        if (cameraProcessedTimes.isEmpty()) {
            return 0;
        }

        // 임계 시간 계산 (설정 기반)
        LocalDateTime thresholdTime = LocalDateTime.now().minusMinutes(inactiveThresholdMinutes);

        // 오래된 데이터와 최신 데이터 분리
        Map<UUID, LocalDateTime> recentData = new java.util.HashMap<>();
        Map<UUID, LocalDateTime> oldData = new java.util.HashMap<>();

        for (Map.Entry<UUID, LocalDateTime> entry : cameraProcessedTimes.entrySet()) {
            if (entry.getValue().isBefore(thresholdTime)) {
                oldData.put(entry.getKey(), entry.getValue());
            } else {
                recentData.put(entry.getKey(), entry.getValue());
            }
        }

        int updateCount = 0;

        // 오래된 데이터는 status = false로 설정
        if (!oldData.isEmpty()) {
            log.warn("Found {} cameras with old processed time (>{} min). Setting status to false.",
                    oldData.size(), inactiveThresholdMinutes);
            // 감지 토글 off 카메라는 동기화 제외로 lastProcessedAt 갱신이 의도적으로 멈추므로
            // stale(장애)로 오판해 status=false 로 강등하면 안 된다. 운영 규모(노드당 카메라 >50)에서는
            // 개별 경로가 아니라 이 배치 경로를 타므로, oldData 갱신도 is_inference=true 로 게이트한다. (FSIF-1469)
            String sqlOld = "UPDATE camera SET " +
                           "last_processed_at = ?, " +
                           "updated_at = ?, " +
                           "status = false " +
                           "WHERE id = ? AND is_deleted = false AND is_inference = true";
            updateCount += executeBatchUpdate(sqlOld, oldData);
        }
        
        // 최신 데이터는 status = true로 설정
        if (!recentData.isEmpty()) {
            log.debug("Updating {} cameras with recent processed time.", recentData.size());
            String sqlRecent = "UPDATE camera SET " +
                             "last_processed_at = ?, " +
                             "updated_at = ?, " +
                             "status = true " +
                             "WHERE id = ? AND is_deleted = false";
            updateCount += executeBatchUpdate(sqlRecent, recentData);
        }
        
        return updateCount;
    }
    
    private int executeBatchUpdate(String sql, Map<UUID, LocalDateTime> cameraData) {
        LocalDateTime now = LocalDateTime.now();
        
        return jdbcTemplate.execute(sql, (PreparedStatement ps) -> {
            int batchCount = 0;
            int updateCount = 0;
            
            for (Map.Entry<UUID, LocalDateTime> entry : cameraData.entrySet()) {
                UUID cameraId = entry.getKey();
                LocalDateTime processedTime = entry.getValue();
                
                ps.setTimestamp(1, Timestamp.valueOf(processedTime));
                ps.setTimestamp(2, Timestamp.valueOf(now));
                ps.setObject(3, cameraId);
                
                ps.addBatch();
                batchCount++;
                
                // 배치 크기가 100개에 도달하면 실행
                if (batchCount % 100 == 0) {
                    int[] results = ps.executeBatch();
                    updateCount += countSuccessfulUpdates(results);
                    log.debug("Executed batch of {} updates", batchCount);
                }
            }
            
            // 남은 배치 실행
            if (batchCount % 100 != 0) {
                int[] results = ps.executeBatch();
                updateCount += countSuccessfulUpdates(results);
                log.debug("Executed final batch");
            }
            
            return updateCount;
        });
    }

    private int countSuccessfulUpdates(int[] results) {
        int count = 0;
        int failedCount = 0;
        for (int result : results) {
            if (result > 0 || result == PreparedStatement.SUCCESS_NO_INFO) {
                count++;
            } else {
                failedCount++;
            }
        }
        if (failedCount > 0) {
            log.warn("Batch update had {} failed updates out of {} total", failedCount, results.length);
        }
        return count;
    }

    // 청크 단위로 처리하는 메서드
    @Transactional
    public int batchUpdateCameraLastProcessedAtInChunks(Map<UUID, LocalDateTime> cameraProcessedTimes, int chunkSize) {
        if (cameraProcessedTimes.isEmpty()) {
            return 0;
        }

        log.info("Processing {} cameras in chunks of {}", cameraProcessedTimes.size(), chunkSize);
        
        List<Map.Entry<UUID, LocalDateTime>> entryList = List.copyOf(cameraProcessedTimes.entrySet());
        int totalUpdated = 0;
        
        for (int i = 0; i < entryList.size(); i += chunkSize) {
            int endIndex = Math.min(i + chunkSize, entryList.size());
            List<Map.Entry<UUID, LocalDateTime>> chunk = entryList.subList(i, endIndex);
            
            Map<UUID, LocalDateTime> chunkMap = chunk.stream()
                    .collect(java.util.stream.Collectors.toMap(
                            Map.Entry::getKey, 
                            Map.Entry::getValue
                    ));
            
            try {
                int chunkUpdated = batchUpdateCameraLastProcessedAt(chunkMap);
                totalUpdated += chunkUpdated;
                
                log.debug("Processed chunk {}-{}: {} updated", i + 1, endIndex, chunkUpdated);
                
                // 청크 사이에 짧은 대기 시간 (CPU 부하 분산)
                if (endIndex < entryList.size()) {
                    try {
                        Thread.sleep(10); // 10ms 대기
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        log.warn("Batch processing interrupted");
                        break;
                    }
                }
            } catch (Exception e) {
                log.error("Failed to process chunk {}-{}: {}", i + 1, endIndex, e.getMessage());
                // 실패한 청크는 건너뛰고 계속 처리
            }
        }
        
        log.info("Completed batch update: {} total cameras updated", totalUpdated);
        return totalUpdated;
    }
}