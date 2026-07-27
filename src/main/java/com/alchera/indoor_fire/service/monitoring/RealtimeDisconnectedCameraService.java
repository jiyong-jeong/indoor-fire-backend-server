package com.alchera.indoor_fire.service.monitoring;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.database.entity.DisconnectedCamera;
import com.alchera.indoor_fire.database.repository.DeviceMonitoringRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.DisconnectedCameraRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * 실시간 연결 끊긴 카메라 확인 및 알람 서비스
 * 주기적으로 각 디바이스의 최신 모니터링 데이터를 확인하여 연결 끊긴 카메라를 감지
 */
@Service
@Slf4j
public class RealtimeDisconnectedCameraService {

  private final DeviceRepository deviceRepository;
  private final DeviceMonitoringRepository deviceMonitoringRepository;
  private final DisconnectedCameraRepository disconnectedCameraRepository;
  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  @Value("${slack.webhook.disconnected.camera.realtime.url:}")
  private String realtimeWebhookUrl;

  private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

  public RealtimeDisconnectedCameraService(
      DeviceRepository deviceRepository,
      DeviceMonitoringRepository deviceMonitoringRepository,
      DisconnectedCameraRepository disconnectedCameraRepository,
      RestTemplate restTemplate,
      ObjectMapper objectMapper) {
    this.deviceRepository = deviceRepository;
    this.deviceMonitoringRepository = deviceMonitoringRepository;
    this.disconnectedCameraRepository = disconnectedCameraRepository;
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  /**
   * 모든 활성 디바이스의 최신 모니터링 데이터를 확인하여 연결 끊긴 카메라 알람 전송
   */
  @Transactional(readOnly = true)
  public void checkAllDevicesAndSendAlerts() {
    if (realtimeWebhookUrl == null || realtimeWebhookUrl.isEmpty()) {
      log.debug("Realtime webhook URL not configured. Skipping realtime check.");
      return;
    }

    log.info("Starting realtime disconnected camera check for all devices");

    // 활성 디바이스 목록 조회
    List<Device> activeDevices = deviceRepository.findByIsActiveTrueAndIsDeletedFalse();
    
    int totalDisconnectedCameras = 0;
    Map<String, DeviceDisconnectedInfo> disconnectedByDevice = new HashMap<>();

    for (Device device : activeDevices) {
      // 각 디바이스의 최신 모니터링 데이터 조회
      DeviceMonitoring latestMonitoring = deviceMonitoringRepository
          .findTopByDeviceOrderByCreatedAtDesc(device)
          .orElse(null);
      
      if (latestMonitoring == null) {
        log.debug("No monitoring data found for device: {}", device.getId());
        continue;
      }

      // 최신 모니터링의 연결 끊긴 카메라 조회
      List<DisconnectedCamera> disconnectedCameras = disconnectedCameraRepository
          .findByMonitoringIdWithDetails(latestMonitoring.getId());
      
      if (!disconnectedCameras.isEmpty()) {
        DeviceDisconnectedInfo info = new DeviceDisconnectedInfo();
        info.deviceName = device.getName();
        info.deviceId = device.getId();
        info.clientName = device.getClient().getName();
        info.clientId = device.getClient().getId();
        info.lastMonitoringTime = latestMonitoring.getCreatedAt();
        info.disconnectedCameras = disconnectedCameras;
        info.disconnectedCount = disconnectedCameras.size();
        
        disconnectedByDevice.put(device.getId().toString(), info);
        totalDisconnectedCameras += disconnectedCameras.size();
      }
    }

    // 연결 끊긴 카메라가 있으면 알람 전송
    if (totalDisconnectedCameras > 0) {
      sendRealtimeAlert(disconnectedByDevice, totalDisconnectedCameras);
    } else {
      log.info("No disconnected cameras found in recent monitoring data");
    }
  }

  /**
   * 특정 디바이스의 최신 모니터링 데이터 기준 연결 끊긴 카메라 확인
   */
  @Transactional(readOnly = true)
  public void checkDeviceAndSendAlert(UUID deviceId) {
    if (realtimeWebhookUrl == null || realtimeWebhookUrl.isEmpty()) {
      log.debug("Realtime webhook URL not configured. Skipping check for device: {}", deviceId);
      return;
    }

    log.info("Checking disconnected cameras for device: {}", deviceId);

    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null || device.getIsDeleted()) {
      log.warn("Device not found or deleted: {}", deviceId);
      return;
    }

    // 최신 모니터링 데이터 조회
    DeviceMonitoring latestMonitoring = deviceMonitoringRepository
        .findTopByDeviceOrderByCreatedAtDesc(device)
        .orElse(null);
    
    if (latestMonitoring == null) {
      log.debug("No monitoring data found for device: {}", deviceId);
      return;
    }

    // 연결 끊긴 카메라 조회
    List<DisconnectedCamera> disconnectedCameras = disconnectedCameraRepository
        .findByMonitoringIdWithDetails(latestMonitoring.getId());
    
    if (!disconnectedCameras.isEmpty()) {
      sendDeviceAlert(device, latestMonitoring, disconnectedCameras);
    }
  }

  /**
   * 전체 디바이스 알람 전송
   */
  private void sendRealtimeAlert(Map<String, DeviceDisconnectedInfo> disconnectedByDevice, int totalCount) {
    StringBuilder message = new StringBuilder();
    
    message.append("🚨 실시간 카메라 연결 상태 알람\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
    message.append(String.format("⏰ 확인 시간: %s\n", LocalDateTime.now().format(TIME_FORMATTER)));
    message.append(String.format("🔌 연결 끊김 감지: %d개 카메라\n", totalCount));
    message.append(String.format("📱 영향받은 디바이스: %d개\n\n", disconnectedByDevice.size()));
    
    message.append("상세 내역\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    
    for (DeviceDisconnectedInfo info : disconnectedByDevice.values()) {
      message.append(String.format("\n🏢 %s\n", info.clientName));
      message.append(String.format("📱 %s\n", info.deviceName));
      message.append(String.format("   • 마지막 확인: %s\n", 
          info.lastMonitoringTime.format(TIME_FORMATTER)));
      message.append(String.format("   • 연결 끊긴 카메라: %d개\n", info.disconnectedCount));
      
      for (DisconnectedCamera dc : info.disconnectedCameras) {
        message.append(String.format("      - %s\n", dc.getCamera().getName()));
      }
    }
    
    message.append("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    message.append("즉시 확인이 필요합니다!");
    
    sendSlackMessage(message.toString());
  }

  /**
   * 개별 디바이스 알람 전송
   */
  private void sendDeviceAlert(Device device, DeviceMonitoring monitoring, List<DisconnectedCamera> disconnectedCameras) {
    StringBuilder message = new StringBuilder();
    
    message.append("⚠️ 카메라 연결 끊김 감지\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━\n\n");
    message.append(String.format("🏢 고객사: %s\n", device.getClient().getName()));
    message.append(String.format("📱 디바이스: %s\n", device.getName()));
    message.append(String.format("⏰ 확인 시간: %s\n", monitoring.getCreatedAt().format(TIME_FORMATTER)));
    message.append(String.format("🔌 연결 끊긴 카메라: %d개\n\n", disconnectedCameras.size()));
    
    message.append("카메라 목록:\n");
    for (DisconnectedCamera dc : disconnectedCameras) {
      message.append(String.format("• %s (ID: %s)\n", 
          dc.getCamera().getName(), 
          dc.getCamera().getId().toString().substring(0, 8)));
    }
    
    sendSlackMessage(message.toString());
  }

  /**
   * Slack 메시지 전송
   */
  private void sendSlackMessage(String message) {
    try {
      Map<String, Object> payload = new HashMap<>();
      payload.put("text", message);

      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);

      String jsonPayload = objectMapper.writeValueAsString(payload);
      HttpEntity<String> request = new HttpEntity<>(jsonPayload, headers);

      ResponseEntity<String> response = restTemplate.postForEntity(
          realtimeWebhookUrl, request, String.class);

      if (response.getStatusCode().is2xxSuccessful()) {
        log.info("Realtime alert sent successfully");
      } else {
        log.error("Failed to send realtime alert. Status: {}", response.getStatusCode());
      }
    } catch (Exception e) {
      log.error("Failed to send realtime disconnected camera alert", e);
    }
  }

  // 내부 클래스
  private static class DeviceDisconnectedInfo {
    String deviceName;
    UUID deviceId;
    String clientName;
    UUID clientId;
    LocalDateTime lastMonitoringTime;
    List<DisconnectedCamera> disconnectedCameras;
    int disconnectedCount;
  }
}