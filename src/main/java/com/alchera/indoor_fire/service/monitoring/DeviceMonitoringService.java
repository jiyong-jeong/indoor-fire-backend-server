package com.alchera.indoor_fire.service.monitoring;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.database.entity.DisconnectedCamera;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.DeviceMonitoringRepository;
import com.alchera.indoor_fire.database.repository.DisconnectedCameraRepository;
import com.alchera.indoor_fire.dto.request.external.monitoring.RequestMonitoringDto;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DeviceMonitoringService {

  private final DeviceMonitoringRepository deviceMonitoringRepository;
  private final DisconnectedCameraRepository disconnectedCameraRepository;
  private final CameraRepository cameraRepository;

  public DeviceMonitoringService(
      DeviceMonitoringRepository deviceMonitoringRepository,
      DisconnectedCameraRepository disconnectedCameraRepository,
      CameraRepository cameraRepository) {
    this.deviceMonitoringRepository = deviceMonitoringRepository;
    this.disconnectedCameraRepository = disconnectedCameraRepository;
    this.cameraRepository = cameraRepository;
  }

  @Transactional
  public DeviceMonitoring saveMonitoringData(Device device, RequestMonitoringDto requestDto) {
    log.info("Saving monitoring data for device: {}", device.getId());

    DeviceMonitoring monitoring = new DeviceMonitoring(device);
    monitoring.setCreatedAt(requestDto.getTimestamp());
    monitoring.setAvgFrameCaptureSuccessRate(requestDto.getAvgFrameCaptureSuccessRate());
    monitoring.setAvgProcessingTimeMs(requestDto.getAvgProcessingTimeMs());
    monitoring.setAvgFireDetectionTimeMs(requestDto.getAvgFireDetectionTimeMs());
    monitoring.setAvgAnonymizationTimeMs(requestDto.getAvgAnonymizationTimeMs());

    if (requestDto.getCameras() != null) {
      int totalCameras = requestDto.getCameras().size();
      monitoring.setCameraDisconnectedCount(totalCameras);
      log.debug("Total cameras count: {}", totalCameras);
    }

    // 추가 메트릭 설정
    if (requestDto.getAdditionalMetrics() != null) {
      RequestMonitoringDto.AdditionalMetrics metrics = requestDto.getAdditionalMetrics();
      monitoring.setTotalSuccessfulCaptures(metrics.getTotalSuccessfulCaptures());
      monitoring.setTotalCamerasMonitored(metrics.getTotalCamerasMonitored());
      monitoring.setTotalProcessedFrames(metrics.getTotalProcessedFrames());
      monitoring.setTotalCaptureAttempts(metrics.getTotalCaptureAttempts());
      monitoring.setTotalDuplicateImages(metrics.getTotalDuplicateImages());
      monitoring.setTotalFilteredBySize(metrics.getTotalFilteredBySize());
      monitoring.setAvgFilteringRate(metrics.getAvgFilteringRate());
    }

    DeviceMonitoring savedMonitoring = deviceMonitoringRepository.save(monitoring);
    log.info("Monitoring data saved with ID: {}", savedMonitoring.getId());

    // 연결되지 않은 카메라 정보 저장
    saveDisconnectedCameras(device, savedMonitoring, requestDto.getCameras());

    return savedMonitoring;
  }

  public DeviceMonitoring getLatestMonitoringData(Device device) {
    return deviceMonitoringRepository.findTopByDeviceOrderByCreatedAtDesc(device)
        .orElse(null);
  }

  /**
   * 연결되지 않은 카메라 정보를 저장합니다.
   * 모니터링 데이터의 cameras 배열에 포함된 카메라들이 연결되지 않은 카메라입니다.
   */
  private void saveDisconnectedCameras(Device device, DeviceMonitoring monitoring, List<UUID> disconnectedCameraIds) {
    if (disconnectedCameraIds == null || disconnectedCameraIds.isEmpty()) {
      log.debug("No disconnected cameras reported for device: {}", device.getId());
      return;
    }
    
    int savedCount = 0;
    
    // cameras 배열에 있는 카메라들이 연결 끊긴 카메라
    for (UUID cameraId : disconnectedCameraIds) {
      Camera camera = cameraRepository.findById(cameraId).orElse(null);
      
      if (camera != null && camera.getDevice().getId().equals(device.getId())) {
        DisconnectedCamera disconnectedCamera = new DisconnectedCamera(monitoring, camera, device);
        disconnectedCameraRepository.save(disconnectedCamera);
        savedCount++;
        log.debug("Saved disconnected camera: {} for monitoring: {}", cameraId, monitoring.getId());
      } else if (camera == null) {
        log.warn("Camera not found: {}", cameraId);
      } else if (!camera.getDevice().getId().equals(device.getId())) {
        log.warn("Camera {} does not belong to device {}", cameraId, device.getId());
      }
    }
    
    log.info("Saved {} disconnected cameras for device: {}, monitoring: {}", 
        savedCount, device.getId(), monitoring.getId());
  }
}