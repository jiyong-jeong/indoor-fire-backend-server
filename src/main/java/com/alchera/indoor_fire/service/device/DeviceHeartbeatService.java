package com.alchera.indoor_fire.service.device;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.repository.DeviceRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * AI Box 가 일정 시간 이상 POST /devices/config 를 보내지 않으면 Device 를 FAILED 로 전이하고
 * 소속 카메라를 비활성화하는 스케줄러.
 *
 * 멀티 인스턴스 + non-sticky LB 환경을 가정하므로 인메모리가 아닌 DB 의 last_config_at 컬럼을
 * 진실의 원천으로 사용한다. 같은 동작이 여러 인스턴스에서 동시에 일어나지 않도록
 * PostgreSQL Advisory Lock 으로 가드한다.
 */
@Service
@Slf4j
public class DeviceHeartbeatService {

    // CameraInactiveDetectionService 의 987654321L 과 구분되는 별도 lock id.
    private static final long HEARTBEAT_LOCK_ID = 987654322L;

    private final JdbcTemplate jdbcTemplate;
    private final DeviceRepository deviceRepository;
    private final DeviceService deviceService;

    @Value("${device.config.heartbeat.timeout.seconds:180}")
    private long timeoutSeconds;

    public DeviceHeartbeatService(JdbcTemplate jdbcTemplate,
                                  DeviceRepository deviceRepository,
                                  DeviceService deviceService) {
        this.jdbcTemplate = jdbcTemplate;
        this.deviceRepository = deviceRepository;
        this.deviceService = deviceService;
    }

    /**
     * timeout 초과 device 를 FAILED 로 전이시킨다.
     *
     * 락 획득 실패 = 다른 인스턴스가 이미 처리 중이라는 뜻이므로 그냥 패스한다.
     * 다음 주기 (`device.config.heartbeat.check.interval.ms`) 에 다시 시도하면 충분.
     */
    @Scheduled(fixedRateString = "${device.config.heartbeat.check.interval.ms:30000}")
    public void checkHeartbeats() {
        Boolean lockAcquired = tryAcquireAdvisoryLock();
        if (lockAcquired == null || !lockAcquired) {
            log.debug("Heartbeat advisory lock not acquired (another instance is running). Skipping this tick.");
            return;
        }

        try {
            LocalDateTime threshold = LocalDateTime.now().minusSeconds(timeoutSeconds);
            List<UUID> staleDeviceIds = deviceRepository.findIdsForHeartbeatLoss(threshold);

            if (staleDeviceIds.isEmpty()) {
                log.debug("No devices exceeded heartbeat timeout ({}s).", timeoutSeconds);
                return;
            }

            log.warn("Found {} devices with heartbeat older than {}s — marking FAILED.",
                    staleDeviceIds.size(), timeoutSeconds);

            for (UUID deviceId : staleDeviceIds) {
                try {
                    deviceService.deactivateForHeartbeatLoss(deviceId);
                } catch (Exception e) {
                    // 한 device 처리 실패가 나머지를 막지 않도록 격리.
                    log.error("Failed to deactivate device {} on heartbeat loss: {}", deviceId, e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("Heartbeat check failed: {}", e.getMessage(), e);
        } finally {
            releaseAdvisoryLock();
        }
    }

    private Boolean tryAcquireAdvisoryLock() {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT pg_try_advisory_lock(?)",
                    Boolean.class,
                    HEARTBEAT_LOCK_ID);
        } catch (Exception e) {
            log.error("Failed to acquire heartbeat advisory lock: {}", e.getMessage());
            return false;
        }
    }

    private void releaseAdvisoryLock() {
        try {
            jdbcTemplate.queryForObject(
                    "SELECT pg_advisory_unlock(?)",
                    Boolean.class,
                    HEARTBEAT_LOCK_ID);
        } catch (Exception e) {
            log.error("Failed to release heartbeat advisory lock: {}", e.getMessage());
        }
    }
}
