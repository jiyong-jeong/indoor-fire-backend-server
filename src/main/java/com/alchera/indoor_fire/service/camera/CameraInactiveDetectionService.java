package com.alchera.indoor_fire.service.camera;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class CameraInactiveDetectionService {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    @Autowired
    private CameraService cameraService;
    
    // Advisory Lock ID (고유한 값 사용)
    private static final long CAMERA_INACTIVE_LOCK_ID = 987654321L;
    
    // 설정 파일에서 임계값 읽기. 다른 카메라 스케줄러들과 동일한 키/디폴트(1440분=24h)로 통일.
    @Value("${camera.inactive.threshold.minutes:1440}")
    private int inactiveThresholdMinutes;
    
    // 2025-02-19: 5분 스케줄러 비활성화
    // - 10분 스케줄러(CameraSchedulerService)에서 status 관리하도록 통합
    // - 중복 처리 및 경쟁 조건 방지
    // @Scheduled(fixedRateString = "${camera.inactive.check.interval:300000}")
    public void detectAndDeactivateInactiveCameras() {
        long startTime = System.currentTimeMillis();
        log.debug("Starting inactive camera detection process");
        
        // 재시도 설정
        final int maxRetries = 10;
        final long initialRetryDelay = 1000; // 1초
        long retryDelay = initialRetryDelay;
        
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            // Advisory Lock 획득 시도
            Boolean lockAcquired = tryAcquireAdvisoryLock();
            
            if (lockAcquired) {
                try {
                    log.info("Advisory lock acquired on attempt {}. Processing inactive cameras with threshold: {} minutes", 
                             attempt, inactiveThresholdMinutes);
                    
                    // 비활성 카메라 감지 및 업데이트
                    int deactivatedCount = cameraService.deactivateInactiveCameras(inactiveThresholdMinutes);
                    
                    long duration = System.currentTimeMillis() - startTime;
                    
                    if (deactivatedCount > 0) {
                        log.warn("Deactivated {} cameras that were inactive for more than {} minutes. Duration: {}ms", 
                                deactivatedCount, inactiveThresholdMinutes, duration);
                    } else {
                        log.debug("No inactive cameras found. Duration: {}ms", duration);
                    }
                    
                    return; // 성공적으로 완료
                    
                } catch (Exception e) {
                    log.error("Error during inactive camera detection: {}", e.getMessage(), e);
                } finally {
                    // Advisory Lock 해제
                    releaseAdvisoryLock();
                    log.debug("Advisory lock released");
                }
                return; // 작업 수행 후 종료 (성공/실패 무관)
            }
            
            // 락 획득 실패 시 재시도
            if (attempt < maxRetries) {
                log.debug("Failed to acquire lock on attempt {}. Retrying in {}ms...", attempt, retryDelay);
                try {
                    Thread.sleep(retryDelay);
                    // 지수 백오프: 1초 -> 2초 -> 4초 -> ... -> 최대 30초
                    retryDelay = Math.min(retryDelay * 2, 30000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("Retry interrupted. Stopping retry attempts.");
                    return;
                }
            } else {
                log.warn("Failed to acquire advisory lock after {} attempts. Another server is likely still processing.", maxRetries);
            }
        }
    }
    
    /**
     * PostgreSQL Advisory Lock 획득 시도
     * @return true if lock acquired, false otherwise
     */
    private Boolean tryAcquireAdvisoryLock() {
        try {
            return jdbcTemplate.queryForObject(
                "SELECT pg_try_advisory_lock(?)",
                Boolean.class,
                CAMERA_INACTIVE_LOCK_ID
            );
        } catch (Exception e) {
            log.error("Failed to acquire advisory lock: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * PostgreSQL Advisory Lock 해제
     */
    private void releaseAdvisoryLock() {
        try {
            jdbcTemplate.queryForObject(
                "SELECT pg_advisory_unlock(?)",
                Boolean.class,
                CAMERA_INACTIVE_LOCK_ID
            );
        } catch (Exception e) {
            log.error("Failed to release advisory lock: {}", e.getMessage());
        }
    }
    
    /**
     * 현재 Lock 상태 확인 (디버깅용)
     */
    public void checkLockStatus() {
        try {
            String query = "SELECT pid, locktype, objid, granted " +
                          "FROM pg_locks " +
                          "WHERE locktype = 'advisory' AND objid = ?";
            
            jdbcTemplate.query(query, rs -> {
                log.info("Lock Status - PID: {}, Granted: {}", 
                        rs.getInt("pid"), 
                        rs.getBoolean("granted"));
            }, CAMERA_INACTIVE_LOCK_ID);
            
        } catch (Exception e) {
            log.error("Failed to check lock status: {}", e.getMessage());
        }
    }
    
    /**
     * 수동으로 비활성 카메라 감지 실행 (관리자용)
     */
    public void manualDetection() {
        log.info("Manual inactive camera detection triggered");
        detectAndDeactivateInactiveCameras();
    }
}