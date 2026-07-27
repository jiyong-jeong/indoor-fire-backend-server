package com.alchera.indoor_fire.controller.internal.monitoring;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.alchera.indoor_fire.service.monitoring.DisconnectedCameraNotificationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/monitoring/disconnected-cameras")
@Tag(name = "Disconnected Camera Monitoring", description = "연결 끊긴 카메라 모니터링 API")
@Slf4j
public class DisconnectedCameraController {

  private final DisconnectedCameraNotificationService notificationService;

  public DisconnectedCameraController(DisconnectedCameraNotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @PostMapping("/notify/realtime")
  @Operation(summary = "실시간 연결 끊긴 카메라 알림 전송", description = "각 디바이스의 최신 모니터링 데이터를 기준으로 현재 연결이 끊긴 카메라 정보를 Slack으로 전송합니다.")
  @ApiResponse(responseCode = "200", description = "알림 전송 성공")
  @ApiResponse(responseCode = "500", description = "알림 전송 실패")
  public ResponseEntity<String> sendRealtimeNotification() {
    log.info("==== REALTIME DISCONNECTED CAMERA NOTIFICATION TRIGGERED ====");
    log.info("API called at: {}", java.time.LocalDateTime.now());
    
    try {
      notificationService.sendRealtimeDisconnectedCameraNotification();
      log.info("Realtime notification service completed successfully");
      return ResponseEntity.ok("Realtime disconnected camera notification process completed");
    } catch (Exception e) {
      log.error("Failed to send realtime notification", e);
      return ResponseEntity.internalServerError()
          .body("Failed to send realtime notification: " + e.getMessage());
    }
  }
}