package com.alchera.indoor_fire.service.camera;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class CameraSchedulerService {

    private final CameraConfigMemoryService cameraConfigMemoryService;
    private final CameraService cameraService;
    private final CameraBatchUpdateService cameraBatchUpdateService;

    private static final int DEFAULT_CHUNK_SIZE = 200; // 청크당 처리할 카메라 수
    private static final int MAX_CAMERAS_FOR_INDIVIDUAL_UPDATE = 50; // 개별 업데이트 임계값

    // RTSP 단절 판정 임계 (분). application.properties 의 camera.inactive.threshold.minutes 와 단일 진실로 사용.
    @Value("${camera.inactive.threshold.minutes:1440}")
    private int inactiveThresholdMinutes;

    public CameraSchedulerService(CameraConfigMemoryService cameraConfigMemoryService,
                                  CameraService cameraService,
                                  CameraBatchUpdateService cameraBatchUpdateService) {
        this.cameraConfigMemoryService = cameraConfigMemoryService;
        this.cameraService = cameraService;
        this.cameraBatchUpdateService = cameraBatchUpdateService;
    }

    @Scheduled(fixedRate = 600000) // 10분 = 600,000 밀리초
    public void syncCameraProcessedTimesToDatabase() {
        log.info("Starting scheduled sync of camera processed times to database");
        
        Map<UUID, LocalDateTime> cameraProcessedTimes = cameraConfigMemoryService.getAllCameraProcessedTimes();
        
        if (cameraProcessedTimes.isEmpty()) {
            log.info("No camera processed times in memory - checking all active cameras for stale data");
            // 메모리에 데이터가 없어도 DB에서 활성 카메라들을 체크하여 오래된 카메라 비활성화
            checkAndDeactivateStaleCameras();
            return;
        }

        int totalCameras = cameraProcessedTimes.size();
        long startTime = System.currentTimeMillis();
        
        log.info("Syncing {} camera processed times to database", totalCameras);

        try {
            int updatedCount;
            
            // 카메라 수에 따라 처리 방식 결정
            if (totalCameras <= MAX_CAMERAS_FOR_INDIVIDUAL_UPDATE) {
                // 소량의 카메라: 개별 업데이트 (더 정확한 에러 핸들링)
                updatedCount = processIndividualUpdates(cameraProcessedTimes);
            } else {
                // 대량의 카메라: 배치 업데이트 (성능 우선)
                updatedCount = processBatchUpdates(cameraProcessedTimes);
            }
            
            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            
            log.info("Completed sync - Total: {}, Updated: {}, Duration: {}ms", 
                    totalCameras, updatedCount, duration);

            // 메모리 캐시는 유지 (삭제하지 않음)
            log.info("Updates successful, keeping memory cache for continuity");
            
        } catch (Exception e) {
            log.error("Failed to sync camera processed times: {}", e.getMessage(), e);
        }
    }

    private int processIndividualUpdates(Map<UUID, LocalDateTime> cameraProcessedTimes) {
        log.debug("Using individual update mode for {} cameras", cameraProcessedTimes.size());
        
        int successCount = 0;
        int errorCount = 0;
        int oldDataCount = 0;

        // 임계 시간 계산 (설정 기반)
        LocalDateTime thresholdTime = LocalDateTime.now().minusMinutes(inactiveThresholdMinutes);

        for (Map.Entry<UUID, LocalDateTime> entry : cameraProcessedTimes.entrySet()) {
            UUID cameraId = entry.getKey();
            LocalDateTime processedTime = entry.getValue();

            try {
                // 먼저 lastProcessedAt을 무조건 업데이트
                int updateCount = cameraService.updateCameraLastProcessedAtIfNewer(cameraId, processedTime);
                if (updateCount > 0) {
                    successCount++;
                    log.info("Successfully updated camera {} lastProcessedAt to: {}", cameraId, processedTime);
                } else {
                    log.warn("Failed to update camera {} - updateCount was 0. ProcessedTime: {}", cameraId, processedTime);
                }

                // 설정 임계값 이상 오래된 데이터 체크하여 status 업데이트
                if (processedTime.isBefore(thresholdTime)) {
                    log.warn("Camera {} has old processed time: {} (older than {} minutes). Setting status to false.",
                            cameraId, processedTime, inactiveThresholdMinutes);
                    // 오래된 데이터는 status를 false로 설정
                    cameraService.deactivateSingleCamera(cameraId);
                    oldDataCount++;
                }
            } catch (Exception e) {
                errorCount++;
                log.error("Failed to update camera {} lastProcessedAt: {}", cameraId, e.getMessage());
            }
        }
        
        if (oldDataCount > 0) {
            log.warn("Individual updates completed - Success: {}, Old data (status=false): {}, Errors: {}", 
                    successCount, oldDataCount, errorCount);
        } else {
            log.debug("Individual updates completed - Success: {}, Errors: {}", successCount, errorCount);
        }
        return successCount;
    }

    private int processBatchUpdates(Map<UUID, LocalDateTime> cameraProcessedTimes) {
        log.debug("Using batch update mode for {} cameras", cameraProcessedTimes.size());
        
        try {
            return cameraBatchUpdateService.batchUpdateCameraLastProcessedAtInChunks(
                    cameraProcessedTimes, DEFAULT_CHUNK_SIZE);
        } catch (Exception e) {
            log.error("Batch update failed, falling back to individual updates: {}", e.getMessage());
            return processIndividualUpdates(cameraProcessedTimes);
        }
    }

    // 메모리 캐시 클리어 메서드는 더 이상 사용하지 않음 (주석 처리)
    // private void clearMemoryCache() {
    //     // 성공적으로 동기화된 데이터를 메모리에서 제거
    //     Map<UUID, LocalDateTime> allTimes = cameraConfigMemoryService.getAllCameraProcessedTimes();
    //     for (UUID cameraId : allTimes.keySet()) {
    //         cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
    //     }
    // }

    private void checkAndDeactivateStaleCameras() {
        try {
            // 임계 시간 계산 (설정 기반)
            LocalDateTime thresholdTime = LocalDateTime.now().minusMinutes(inactiveThresholdMinutes);

            // 활성 상태인 카메라 중 lastProcessedAt이 임계 시간보다 오래된 카메라 찾기
            List<UUID> staleCameraIds = cameraService.findActiveCamerasWithStaleProcessedTime(thresholdTime);

            if (staleCameraIds.isEmpty()) {
                log.info("No stale active cameras found");
                return;
            }

            log.warn("Found {} active cameras with lastProcessedAt older than {} minutes - deactivating them",
                    staleCameraIds.size(), inactiveThresholdMinutes);
            
            int deactivatedCount = 0;
            for (UUID cameraId : staleCameraIds) {
                try {
                    cameraService.deactivateSingleCamera(cameraId);
                    deactivatedCount++;
                    log.info("Deactivated stale camera: {}", cameraId);
                } catch (Exception e) {
                    log.error("Failed to deactivate camera {}: {}", cameraId, e.getMessage());
                }
            }
            
            log.info("Deactivated {} out of {} stale cameras", deactivatedCount, staleCameraIds.size());
            
        } catch (Exception e) {
            log.error("Failed to check and deactivate stale cameras: {}", e.getMessage(), e);
        }
    }

    // 수동으로 즉시 동기화를 트리거할 수 있는 메서드 (관리용)
    public void forceSyncNow() {
        log.info("Manual sync triggered");
        syncCameraProcessedTimesToDatabase();
    }
}