package com.alchera.indoor_fire.service.monitoring;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.DeviceMonitoringRepository;
import com.alchera.indoor_fire.database.repository.DisconnectedCameraRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DisconnectedCameraNotificationService {

  private final DisconnectedCameraRepository disconnectedCameraRepository;
  private final DeviceRepository deviceRepository;
  private final DeviceMonitoringRepository deviceMonitoringRepository;
  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  @Value("${slack.webhook.disconnected.camera.url:}")
  private String disconnectedCameraWebhookUrl;

  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
  private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

  public DisconnectedCameraNotificationService(
      DisconnectedCameraRepository disconnectedCameraRepository,
      DeviceRepository deviceRepository,
      DeviceMonitoringRepository deviceMonitoringRepository,
      RestTemplate restTemplate,
      ObjectMapper objectMapper) {
    this.disconnectedCameraRepository = disconnectedCameraRepository;
    this.deviceRepository = deviceRepository;
    this.deviceMonitoringRepository = deviceMonitoringRepository;
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  /**
   * 특정 날짜의 연결 끊긴 카메라 정보를 Slack으로 전송
   * @param targetDate 조회할 날짜
   */
  @Transactional(readOnly = true)
  public void sendDailyDisconnectedCameraNotification(LocalDate targetDate) {
    if (disconnectedCameraWebhookUrl == null || disconnectedCameraWebhookUrl.isEmpty()) {
      log.warn("Disconnected camera webhook URL is not configured. Skipping notification.");
      return;
    }

    log.info("Starting disconnected camera notification for date: {}", targetDate);

    LocalDateTime startOfDay = targetDate.atStartOfDay();
    LocalDateTime endOfDay = targetDate.atTime(LocalTime.MAX);

    // 해당 날짜의 모든 연결 끊긴 카메라 조회
    List<DisconnectedCamera> disconnectedCameras = 
        disconnectedCameraRepository.findByCreatedAtBetween(startOfDay, endOfDay);

    if (disconnectedCameras.isEmpty()) {
      log.info("No disconnected cameras found for date: {}", targetDate);
      sendNoDisconnectionMessage(targetDate);
      return;
    }

    // 클라이언트별로 그룹화
    Map<String, ClientCameraGroup> groupedByClient = groupDisconnectedCamerasByClient(disconnectedCameras);

    // Slack 메시지 생성 및 전송
    sendDisconnectedCameraMessage(targetDate, groupedByClient, disconnectedCameras.size());

    log.info("Disconnected camera notification completed for date: {}", targetDate);
  }

  /**
   * 오늘의 연결 끊긴 카메라 알림 전송
   */
  public void sendTodayDisconnectedCameraNotification() {
    sendDailyDisconnectedCameraNotification(LocalDate.now());
  }

  /**
   * 어제의 연결 끊긴 카메라 알림 전송
   */
  public void sendYesterdayDisconnectedCameraNotification() {
    sendDailyDisconnectedCameraNotification(LocalDate.now().minusDays(1));
  }

  /**
   * 실시간 연결 끊긴 카메라 알림 - 각 디바이스의 최신 모니터링 데이터 기준
   */
  @Transactional(readOnly = true)
  public void sendRealtimeDisconnectedCameraNotification() {
    log.info("====== STARTING REALTIME DISCONNECTED CAMERA CHECK ======");
    log.info("Webhook URL configured: {}", disconnectedCameraWebhookUrl != null && !disconnectedCameraWebhookUrl.isEmpty());
    
    if (disconnectedCameraWebhookUrl == null || disconnectedCameraWebhookUrl.isEmpty()) {
      log.error("CRITICAL: Disconnected camera webhook URL is not configured!");
      log.error("Please check slack.webhook.disconnected.camera.url in application properties");
      return;
    }

    log.info("Starting realtime disconnected camera check based on latest monitoring data");

    // 활성 디바이스 목록 조회
    List<Device> activeDevices = deviceRepository.findByIsActiveTrueAndIsDeletedFalse();
    log.info("Found {} active devices", activeDevices.size());
    
    if (activeDevices.isEmpty()) {
      log.warn("No active devices found for disconnected camera check");
      return;
    }

    Map<String, DeviceDisconnectedInfo> disconnectedByDevice = new HashMap<>();
    int totalDisconnectedCount = 0;

    for (Device device : activeDevices) {
      // 각 디바이스의 최신 모니터링 데이터 조회
      DeviceMonitoring latestMonitoring = deviceMonitoringRepository
          .findTopByDeviceOrderByCreatedAtDesc(device)
          .orElse(null);
      
      if (latestMonitoring == null) {
        log.warn("No monitoring data found for device: {} (ID: {})", device.getName(), device.getId());
        continue;
      }
      
      log.info("Device {} - Latest monitoring ID: {}, at: {}", 
          device.getName(), latestMonitoring.getId(), latestMonitoring.getCreatedAt());

      // 최신 모니터링에 연결된 끊긴 카메라 조회
      List<DisconnectedCamera> disconnectedCameras = disconnectedCameraRepository
          .findByDeviceMonitoring(latestMonitoring);
      
      log.info("Device {} - Found {} disconnected cameras for monitoring ID: {}", 
          device.getName(), disconnectedCameras.size(), latestMonitoring.getId());
      
      if (!disconnectedCameras.isEmpty()) {
        DeviceDisconnectedInfo info = new DeviceDisconnectedInfo();
        info.clientName = device.getClient().getName();
        info.clientId = device.getClient().getId().toString();
        info.deviceName = device.getName();
        info.deviceId = device.getId().toString();
        info.aiBoxVersion = device.getAiBoxVersion();
        info.detectionApiVersion = device.getDetectionApiServiceVersion();
        info.lastMonitoringTime = latestMonitoring.getCreatedAt();
        info.disconnectedCameras = disconnectedCameras;
        
        disconnectedByDevice.put(device.getId().toString(), info);
        totalDisconnectedCount += disconnectedCameras.size();
      }
    }

    log.info("====== DISCONNECTED CAMERA CHECK SUMMARY ======");
    log.info("Total disconnected cameras: {}", totalDisconnectedCount);
    log.info("Affected devices: {}", disconnectedByDevice.size());
    log.info("Total active devices checked: {}", activeDevices.size());
    
    if (totalDisconnectedCount > 0) {
      log.info("Sending alert for {} disconnected cameras", totalDisconnectedCount);
      sendRealtimeAlert(disconnectedByDevice, totalDisconnectedCount);
    } else {
      log.info("No disconnected cameras found - Sending normal status notification");
      sendNoDisconnectedCamerasAlert(activeDevices.size());
    }
  }

  /**
   * 실시간 알람 전송
   */
  private void sendRealtimeAlert(Map<String, DeviceDisconnectedInfo> disconnectedByDevice, int totalCount) {
    StringBuilder message = new StringBuilder();
    
    message.append("🚨 실시간 카메라 연결 상태 알람\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
    message.append(String.format("⏰ 확인 시간: %s\n", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
    message.append(String.format("🔌 연결 끊김 감지: %d개 카메라\n", totalCount));
    message.append(String.format("📱 영향받은 디바이스: %d개\n\n", disconnectedByDevice.size()));
    
    message.append("상세 내역\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    
    for (DeviceDisconnectedInfo info : disconnectedByDevice.values()) {
      message.append(String.format("\n🏢 %s\n", info.clientName));
      message.append(String.format("📱 %s\n", info.deviceName));
      message.append(String.format("   • 디바이스 ID: %s\n", info.deviceId));
      message.append(String.format("   • AI Box 버전: %s\n", 
          info.aiBoxVersion != null ? info.aiBoxVersion : "unknown"));
      message.append(String.format("   • Detection API 버전: %s\n", 
          info.detectionApiVersion != null ? info.detectionApiVersion : "unknown"));
      message.append(String.format("   • 마지막 모니터링: %s\n", 
          info.lastMonitoringTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
      message.append(String.format("   • 연결 끊긴 카메라: %d개\n", info.disconnectedCameras.size()));
      
      for (DisconnectedCamera dc : info.disconnectedCameras) {
        message.append(String.format("      - %s (ID: %s)\n", 
            dc.getCamera().getName(), 
            dc.getCamera().getId()));
      }
    }
    
    message.append("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    message.append("⚠️ 즉시 확인이 필요합니다!\n");
    
    sendSlackMessage(message.toString());
  }
  
  /**
   * 연결 끊긴 카메라가 없을 때 정상 상태 알림
   */
  private void sendNoDisconnectedCamerasAlert(int totalDevicesChecked) {
    StringBuilder message = new StringBuilder();
    
    message.append("✅ 카메라 연결 상태 정상\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
    message.append(String.format("⏰ 확인 시간: %s\n", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
    message.append(String.format("📱 확인된 디바이스: %d개\n", totalDevicesChecked));
    message.append("🔌 연결 끊긴 카메라: 없음\n\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    message.append("모든 카메라가 정상적으로 연결되어 있습니다.\n");
    
    sendSlackMessage(message.toString());
  }

  /**
   * 연결 끊긴 카메라를 클라이언트별로 그룹화 (중복 제거)
   */
  private Map<String, ClientCameraGroup> groupDisconnectedCamerasByClient(List<DisconnectedCamera> cameras) {
    Map<String, ClientCameraGroup> grouped = new HashMap<>();
    
    for (DisconnectedCamera dc : cameras) {
      String clientKey = dc.getDevice().getClient().getId().toString();
      
      ClientCameraGroup group = grouped.computeIfAbsent(clientKey, k -> {
        ClientCameraGroup newGroup = new ClientCameraGroup();
        newGroup.clientName = dc.getDevice().getClient().getName();
        newGroup.clientId = dc.getDevice().getClient().getId().toString();
        newGroup.clientDescription = dc.getDevice().getClient().getDescription();
        newGroup.devices = new HashMap<>();
        return newGroup;
      });
      
      String deviceKey = dc.getDevice().getId().toString();
      DeviceCameraGroup deviceGroup = group.devices.computeIfAbsent(deviceKey, k -> {
        DeviceCameraGroup newDeviceGroup = new DeviceCameraGroup();
        newDeviceGroup.deviceName = dc.getDevice().getName();
        newDeviceGroup.deviceId = dc.getDevice().getId().toString();
        newDeviceGroup.aiBoxVersion = dc.getDevice().getAiBoxVersion();
        newDeviceGroup.detectionApiVersion = dc.getDevice().getDetectionApiServiceVersion();
        newDeviceGroup.cameras = new HashMap<>();  // Map으로 변경하여 중복 제거
        return newDeviceGroup;
      });
      
      String cameraKey = dc.getCamera().getId().toString();
      
      // 이미 존재하는 카메라인 경우 끊김 횟수 증가 및 시간 업데이트
      CameraInfo existingCamera = deviceGroup.cameras.get(cameraKey);
      if (existingCamera != null) {
        existingCamera.disconnectionCount++;
        // 가장 최근 끊김 시간으로 업데이트
        if (dc.getCreatedAt().isAfter(existingCamera.lastDisconnectedAt)) {
          existingCamera.lastDisconnectedAt = dc.getCreatedAt();
        }
        // 가장 처음 끊김 시간 유지
        if (dc.getCreatedAt().isBefore(existingCamera.firstDisconnectedAt)) {
          existingCamera.firstDisconnectedAt = dc.getCreatedAt();
        }
      } else {
        // 새로운 카메라 정보 추가
        CameraInfo cameraInfo = new CameraInfo();
        cameraInfo.cameraName = dc.getCamera().getName();
        cameraInfo.cameraId = dc.getCamera().getId().toString();
        cameraInfo.firstDisconnectedAt = dc.getCreatedAt();
        cameraInfo.lastDisconnectedAt = dc.getCreatedAt();
        cameraInfo.disconnectionCount = 1;
        cameraInfo.cameraDescription = dc.getCamera().getDescription();
        
        deviceGroup.cameras.put(cameraKey, cameraInfo);
      }
    }
    
    return grouped;
  }

  /**
   * 연결 끊긴 카메라 정보를 Slack으로 전송
   */
  private void sendDisconnectedCameraMessage(LocalDate targetDate, 
                                            Map<String, ClientCameraGroup> groupedData, 
                                            int totalCount) {
    StringBuilder message = new StringBuilder();
    
    // 헤더
    message.append("📊 일일 카메라 연결 상태 보고서\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
    message.append(String.format("📅 날짜: %s\n", targetDate.format(DATE_FORMATTER)));
    message.append(String.format("🔌 총 연결 끊김 건수: %d건\n", totalCount));
    message.append(String.format("🏢 영향받은 고객사: %d개\n\n", groupedData.size()));
    
    // 클라이언트별 상세 정보
    message.append("📋 상세 내역\n");
    message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    
    int clientIndex = 1;
    for (ClientCameraGroup clientGroup : groupedData.values()) {
      message.append(String.format("\n%d. %s\n", 
          clientIndex++, 
          clientGroup.clientName));
      message.append(String.format("   • ID: %s\n", clientGroup.clientId));
      
      for (DeviceCameraGroup deviceGroup : clientGroup.devices.values()) {
        message.append(String.format("   └ 📱 %s\n", deviceGroup.deviceName));
        message.append(String.format("      • ID: %s\n", deviceGroup.deviceId));
        message.append(String.format("      • AI Box: %s | Detection API: %s\n", 
            deviceGroup.aiBoxVersion != null ? deviceGroup.aiBoxVersion : "unknown",
            deviceGroup.detectionApiVersion != null ? deviceGroup.detectionApiVersion : "unknown"));
        
        for (CameraInfo camera : deviceGroup.cameras.values()) {
          message.append(String.format("      └ 📹 %s\n", camera.cameraName));
          message.append(String.format("         • ID: %s\n", camera.cameraId));
          message.append(String.format("         • 끊김 시간: %s\n", 
              camera.lastDisconnectedAt.format(TIME_FORMATTER)));
        }
      }
    }
    
    // 푸터
    message.append("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    message.append("⚠️ 조치 필요 사항\n");
    message.append("• 네트워크 연결 상태 확인\n");
    message.append("• 카메라 전원 상태 확인\n");
    message.append("• 필요시 현장 점검 수행\n");

    // Slack으로 전송
    sendSlackMessage(message.toString());
  }

  /**
   * 연결 끊긴 카메라가 없을 때 메시지
   */
  private void sendNoDisconnectionMessage(LocalDate targetDate) {
    String message = String.format(
        "✅ 일일 카메라 연결 상태 보고서\n\n" +
        "📅 날짜: %s\n" +
        "🎉 모든 카메라가 정상적으로 연결되어 있습니다!\n" +
        "연결이 끊긴 카메라가 없습니다.",
        targetDate.format(DATE_FORMATTER));
    
    sendSlackMessage(message);
  }

  /**
   * Slack 웹훅으로 메시지 전송
   */
  private void sendSlackMessage(String message) {
    log.info("Attempting to send Slack message to disconnected camera webhook");
    log.debug("Webhook URL: {}", disconnectedCameraWebhookUrl);
    
    try {
      Map<String, Object> payload = new HashMap<>();
      payload.put("text", message);

      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);

      String jsonPayload = objectMapper.writeValueAsString(payload);
      HttpEntity<String> request = new HttpEntity<>(jsonPayload, headers);
      
      log.info("Sending POST request to Slack webhook...");
      ResponseEntity<String> response = restTemplate.postForEntity(
          disconnectedCameraWebhookUrl, request, String.class);

      if (response.getStatusCode().is2xxSuccessful()) {
        log.info("✓ Disconnected camera notification sent successfully to Slack");
      } else {
        log.error("Failed to send notification. Status: {}", response.getStatusCode());
      }
    } catch (Exception e) {
      log.error("✗ Failed to send disconnected camera notification to Slack");
      log.error("Webhook URL: {}", disconnectedCameraWebhookUrl);
      log.error("Error type: {}", e.getClass().getName());
      log.error("Error message: {}", e.getMessage());
      log.error("Full stack trace:", e);
    }
  }

  // 내부 클래스들
  private static class ClientCameraGroup {
    String clientName;
    String clientId;
    String clientDescription;
    Map<String, DeviceCameraGroup> devices;
  }

  private static class DeviceCameraGroup {
    String deviceName;
    String deviceId;
    String aiBoxVersion;
    String detectionApiVersion;
    Map<String, CameraInfo> cameras;  // List에서 Map으로 변경
  }

  private static class CameraInfo {
    String cameraName;
    String cameraId;
    String cameraDescription;
    LocalDateTime firstDisconnectedAt;
    LocalDateTime lastDisconnectedAt;
    int disconnectionCount;
  }

  private static class DeviceDisconnectedInfo {
    String clientName;
    String clientId;
    String deviceName;
    String deviceId;
    String aiBoxVersion;
    String detectionApiVersion;
    LocalDateTime lastMonitoringTime;
    List<DisconnectedCamera> disconnectedCameras;
  }
}