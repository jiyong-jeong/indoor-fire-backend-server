package com.alchera.indoor_fire.service.version;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Version;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.dto.internal.VersionCheckResultDto;
import com.alchera.indoor_fire.service.slack.SlackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VersionCheckService {

  private final DeviceRepository deviceRepository;
  private final VersionService versionService;
  private final SlackService slackService;

  /**
   * Check all devices for outdated versions and send Slack notifications
   */
  public List<VersionCheckResultDto> checkAndNotifyOutdatedVersions() {
    log.info("Starting version check for all devices");
    
    List<VersionCheckResultDto> results = new ArrayList<>();
    
    // Check AI_BOX devices
    List<VersionCheckResultDto> aiBoxResults = checkVersionsForServiceTarget(ServiceTarget.AI_BOX);
    results.addAll(aiBoxResults);
    
    // Check DETECTION_API_SERVICE devices
    List<VersionCheckResultDto> detectionApiResults = checkVersionsForServiceTarget(ServiceTarget.DETECTION_API_SERVICE);
    results.addAll(detectionApiResults);
    
    // Send Slack notification if there are outdated devices
    if (!results.isEmpty()) {
      List<VersionCheckResultDto> outdatedDevices = results.stream()
          .filter(VersionCheckResultDto::getIsOutdated)
          .toList();
      
      if (!outdatedDevices.isEmpty()) {
        log.info("Found {} outdated devices, sending Slack notification", outdatedDevices.size());
        slackService.sendOutdatedVersionAlert(outdatedDevices);
      }
    }
    
    log.info("Version check completed. Total devices checked: {}, Outdated: {}", 
        results.size(), 
        results.stream().filter(VersionCheckResultDto::getIsOutdated).count());
    
    return results;
  }

  /**
   * Check versions for a specific service target
   */
  private List<VersionCheckResultDto> checkVersionsForServiceTarget(ServiceTarget serviceTarget) {
    List<VersionCheckResultDto> results = new ArrayList<>();
    
    try {
      // Get latest version for this service target
      Version latestVersion = versionService.getLatestVersionByServiceTarget(serviceTarget);
      String latestVersionString = latestVersion.getVersion();
      
      // Get all active devices
      List<Device> devices = deviceRepository.findAll();
      
      for (Device device : devices) {
        // Determine which version field to check based on service target
        String currentVersion = null;
        boolean shouldCheck = false;
        
        if (serviceTarget == ServiceTarget.AI_BOX) {
          currentVersion = device.getAiBoxVersion();
          // Check AI_BOX version for all devices that have it
          shouldCheck = currentVersion != null && !currentVersion.isEmpty();
        } else if (serviceTarget == ServiceTarget.DETECTION_API_SERVICE) {
          currentVersion = device.getDetectionApiServiceVersion();
          // Check DETECTION_API_SERVICE version for all devices that have it
          shouldCheck = currentVersion != null && !currentVersion.isEmpty();
        }
        
        if (shouldCheck) {
          boolean isOutdated = !currentVersion.equals(latestVersionString);
          
          VersionCheckResultDto result = VersionCheckResultDto.builder()
              .deviceId(device.getId())
              .deviceName(device.getName())
              .clientName(device.getClient().getName())
              .clientCode(device.getClient().getName())
              .serviceTarget(serviceTarget)
              .currentVersion(currentVersion)
              .latestVersion(latestVersionString)
              .isOutdated(isOutdated)
              .build();
          
          results.add(result);
          
          if (isOutdated) {
            log.warn("Device {} ({}) has outdated {} version: {} (latest: {})",
                device.getName(), device.getId(), serviceTarget,
                currentVersion, latestVersionString);
          }
        }
      }
    } catch (Exception e) {
      log.error("Error checking versions for service target {}: {}", serviceTarget, e.getMessage());
    }
    
    return results;
  }
}