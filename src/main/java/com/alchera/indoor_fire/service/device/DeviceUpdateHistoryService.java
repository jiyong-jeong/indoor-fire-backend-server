package com.alchera.indoor_fire.service.device;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceUpdateHistory;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.DeviceUpdateHistoryRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DeviceUpdateHistoryService {
  private final DeviceUpdateHistoryRepository deviceUpdateHistoryRepository;
  private final DeviceRepository deviceRepository;

  public DeviceUpdateHistoryService(
      DeviceUpdateHistoryRepository deviceUpdateHistoryRepository,
      DeviceRepository deviceRepository) {
    this.deviceUpdateHistoryRepository = deviceUpdateHistoryRepository;
    this.deviceRepository = deviceRepository;
  }

  /**
   * Create a new device update history record
   */
  @Transactional
  public DeviceUpdateHistory createUpdateHistory(
      UUID deviceId,
      ServiceTarget serviceTarget,
      String lastVersion,
      String updatedVersion,
      String description) throws FireScoutError {

    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    DeviceUpdateHistory history = new DeviceUpdateHistory();
    history.setDevice(device);
    history.setServiceTarget(serviceTarget);
    history.setCreatedAt(LocalDateTime.now());
    history.setLastVersion(lastVersion);
    history.setUpdatedVersion(updatedVersion);
    history.setDescription(description);

    log.info("Creating update history for device: {}, service: {}, version: {} -> {}", 
        deviceId, serviceTarget, lastVersion, updatedVersion);

    return deviceUpdateHistoryRepository.save(history);
  }

  /**
   * Start a device update with custom time (creates completed history record)
   */
  @Transactional
  public DeviceUpdateHistory startUpdateWithCustomTime(
      UUID deviceId,
      ServiceTarget serviceTarget,
      String currentVersion,
      String targetVersion,
      String description,
      LocalDateTime customCreatedAt,
      LocalDateTime customCompletedAt) throws FireScoutError {

    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    DeviceUpdateHistory history = new DeviceUpdateHistory();
    history.setDevice(device);
    history.setServiceTarget(serviceTarget);
    
    // Use custom createdAt if provided, otherwise use completedAt
    if (customCreatedAt != null) {
      history.setCreatedAt(customCreatedAt);
    } else if (customCompletedAt != null) {
      history.setCreatedAt(customCompletedAt);
    } else {
      history.setCreatedAt(LocalDateTime.now());
    }
    
    history.setCompletedAt(customCompletedAt != null ? customCompletedAt : LocalDateTime.now());
    history.setLastVersion(currentVersion);
    history.setUpdatedVersion(targetVersion);
    history.setResult(true);  // Mark as successful since it's already applied
    history.setDescription(description);

    log.info("Creating update history with custom time for device: {}, service: {}, version: {} -> {}, createdAt: {}, completedAt: {}", 
        deviceId, serviceTarget, currentVersion, targetVersion, history.getCreatedAt(), history.getCompletedAt());

    return deviceUpdateHistoryRepository.save(history);
  }

  /**
   * Start a device update (creates history record)
   */
  @Transactional
  public DeviceUpdateHistory startUpdate(
      UUID deviceId,
      ServiceTarget serviceTarget,
      String currentVersion,
      String targetVersion,
      String description) throws FireScoutError {

    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // Check if there's an ongoing update
    List<DeviceUpdateHistory> ongoingUpdates = deviceUpdateHistoryRepository
        .findByDeviceAndServiceTargetOrderByCreatedAtDesc(device, serviceTarget);
    
    if (!ongoingUpdates.isEmpty()) {
      DeviceUpdateHistory lastUpdate = ongoingUpdates.get(0);
      if (lastUpdate.getCompletedAt() == null) {
        log.warn("There is an ongoing update for device: {}, service: {}", deviceId, serviceTarget);
        throw new FireScoutError(BaseResponseEnumCode.CODE_01);
      }
    }

    DeviceUpdateHistory history = new DeviceUpdateHistory();
    history.setDevice(device);
    history.setServiceTarget(serviceTarget);
    history.setCreatedAt(LocalDateTime.now());
    history.setLastVersion(currentVersion);
    history.setUpdatedVersion(targetVersion);
    history.setDescription(description);

    log.info("Starting update for device: {}, service: {}, version: {} -> {}", 
        deviceId, serviceTarget, currentVersion, targetVersion);

    return deviceUpdateHistoryRepository.save(history);
  }

  /**
   * Complete a device update
   */
  @Transactional
  public DeviceUpdateHistory completeUpdate(
      UUID historyId,
      boolean success,
      String description) throws FireScoutError {

    DeviceUpdateHistory history = deviceUpdateHistoryRepository.findById(historyId).orElse(null);
    if (history == null) {
      log.error("Update history not found: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    if (history.getCompletedAt() != null) {
      log.warn("Update already completed: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    history.setCompletedAt(LocalDateTime.now());
    history.setResult(success);
    if (description != null) {
      history.setDescription(history.getDescription() + " | " + description);
    }

    log.info("Completed update for history: {}, success: {}", historyId, success);

    return deviceUpdateHistoryRepository.save(history);
  }

  /**
   * Complete a device update with automatic version update
   */
  @Transactional
  public DeviceUpdateHistory completeUpdateWithVersionUpdate(
      UUID historyId,
      boolean success,
      String description) throws FireScoutError {

    DeviceUpdateHistory history = deviceUpdateHistoryRepository.findById(historyId).orElse(null);
    if (history == null) {
      log.error("Update history not found: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    if (history.getCompletedAt() != null) {
      log.warn("Update already completed: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    history.setCompletedAt(LocalDateTime.now());
    history.setResult(success);
    if (description != null) {
      history.setDescription(history.getDescription() + " | " + description);
    }

    // Update device entity with new version info if successful
    if (success) {
      Device device = history.getDevice();
      LocalDateTime now = LocalDateTime.now();
      
      if (history.getServiceTarget() == ServiceTarget.AI_BOX) {
        device.setAiBoxVersion(history.getUpdatedVersion());
        device.setAiBoxUpdatedAt(now);
      } else if (history.getServiceTarget() == ServiceTarget.DETECTION_API_SERVICE) {
        device.setDetectionApiServiceVersion(history.getUpdatedVersion());
        device.setDetectionApiServiceUpdatedAt(now);
      }
      
      device.setUpdatedAt(now);
      deviceRepository.save(device);
    }

    log.info("Completed update for history: {}, success: {}", historyId, success);

    return deviceUpdateHistoryRepository.save(history);
  }

  /**
   * Get update history for a device
   */
  public List<DeviceUpdateHistory> getDeviceUpdateHistory(UUID deviceId) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findByDeviceOrderByCreatedAtDesc(device);
  }

  /**
   * Get update history for a device and specific service
   */
  public List<DeviceUpdateHistory> getDeviceUpdateHistoryByService(
      UUID deviceId, 
      ServiceTarget serviceTarget) throws FireScoutError {
    
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findByDeviceAndServiceTargetOrderByCreatedAtDesc(device, serviceTarget);
  }

  /**
   * Get latest update for a device and service
   */
  public DeviceUpdateHistory getLatestUpdate(
      UUID deviceId,
      ServiceTarget serviceTarget) throws FireScoutError {
    
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findTopByDeviceAndServiceTargetOrderByCreatedAtDesc(device, serviceTarget);
  }

  /**
   * Get update history within date range
   */
  public List<DeviceUpdateHistory> getUpdateHistoryByDateRange(
      UUID deviceId,
      LocalDateTime startDate,
      LocalDateTime endDate) throws FireScoutError {
    
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findByDeviceAndCreatedAtBetween(device, startDate, endDate);
  }

  /**
   * Get failed updates for a device
   */
  public List<DeviceUpdateHistory> getFailedUpdates(UUID deviceId) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findByDeviceAndResult(device, false);
  }

  /**
   * Get successful updates for a device
   */
  public List<DeviceUpdateHistory> getSuccessfulUpdates(UUID deviceId) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceUpdateHistoryRepository.findByDeviceAndResult(device, true);
  }

  /**
   * Check if device has ongoing update
   */
  public boolean hasOngoingUpdate(UUID deviceId, ServiceTarget serviceTarget) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      log.error("Device not found: {}", deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    DeviceUpdateHistory latestUpdate = deviceUpdateHistoryRepository
        .findTopByDeviceAndServiceTargetOrderByCreatedAtDesc(device, serviceTarget);
    
    return latestUpdate != null && latestUpdate.getCompletedAt() == null;
  }

  /**
   * Cancel an ongoing update
   */
  @Transactional
  public DeviceUpdateHistory cancelUpdate(UUID historyId, String reason) throws FireScoutError {
    DeviceUpdateHistory history = deviceUpdateHistoryRepository.findById(historyId).orElse(null);
    if (history == null) {
      log.error("Update history not found: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    if (history.getCompletedAt() != null) {
      log.warn("Update already completed: {}", historyId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    history.setCompletedAt(LocalDateTime.now());
    history.setResult(false);
    history.setDescription(history.getDescription() + " | Cancelled: " + reason);

    log.info("Cancelled update for history: {}, reason: {}", historyId, reason);

    return deviceUpdateHistoryRepository.save(history);
  }
}