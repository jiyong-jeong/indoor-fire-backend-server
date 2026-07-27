package com.alchera.indoor_fire.service.camera;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class CameraConfigMemoryService {

    private final Map<UUID, LocalDateTime> cameraLastProcessedTimes = new ConcurrentHashMap<>();

    public void updateCameraProcessedTime(UUID cameraId, String timeString) {
        try {
            LocalDateTime newProcessedTime = parseTimeString(timeString);
            LocalDateTime existingTime = cameraLastProcessedTimes.get(cameraId);

            // 기존 시간이 없거나, 새로운 시간이 더 이후일 경우에만 업데이트
            if (existingTime == null || newProcessedTime.isAfter(existingTime)) {
                cameraLastProcessedTimes.put(cameraId, newProcessedTime);
                log.info("Updated camera {} processed time to: {} (previous: {})",
                        cameraId, newProcessedTime, existingTime);
            } else {
                log.debug("Skipped updating camera {} - new time {} is not after existing time {}",
                        cameraId, newProcessedTime, existingTime);
            }
        } catch (DateTimeParseException e) {
            log.error("Failed to parse time string '{}' for camera {}: {}", timeString, cameraId, e.getMessage());
        }
    }

    public LocalDateTime getCameraProcessedTime(UUID cameraId) {
        return cameraLastProcessedTimes.get(cameraId);
    }

    public boolean hasCameraProcessedTime(UUID cameraId) {
        return cameraLastProcessedTimes.containsKey(cameraId);
    }

    public void removeCameraProcessedTime(UUID cameraId) {
        LocalDateTime removed = cameraLastProcessedTimes.remove(cameraId);
        if (removed != null) {
            log.info("Removed processed time for camera {}: {}", cameraId, removed);
        }
    }

    public Map<UUID, LocalDateTime> getAllCameraProcessedTimes() {
        return Map.copyOf(cameraLastProcessedTimes);
    }

    public int getCameraCount() {
        return cameraLastProcessedTimes.size();
    }

    private LocalDateTime parseTimeString(String timeString) throws DateTimeParseException {
        try {
            return LocalDateTime.parse(timeString, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException e) {
            log.warn("Failed to parse with ISO_LOCAL_DATE_TIME format, trying alternative formats...");
            try {
                return LocalDateTime.parse(timeString.replace("Z", ""), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException e2) {
                throw new DateTimeParseException("Unable to parse time string: " + timeString, timeString, 0);
            }
        }
    }
}