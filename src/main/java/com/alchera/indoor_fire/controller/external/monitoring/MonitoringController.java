package com.alchera.indoor_fire.controller.external.monitoring;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import org.springframework.validation.BindingResult;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.monitoring.RequestMonitoringDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.monitoring.ResponseMonitoringDto;
import com.alchera.indoor_fire.service.device.DeviceService;
import com.alchera.indoor_fire.service.monitoring.DeviceMonitoringService;
import com.alchera.indoor_fire.service.camera.CameraService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
public class MonitoringController {

  private final DeviceService deviceService;
  private final DeviceMonitoringService deviceMonitoringService;
  private final CameraService cameraService;

  public MonitoringController(DeviceService deviceService, 
                             DeviceMonitoringService deviceMonitoringService,
                             CameraService cameraService) {
    this.deviceService = deviceService;
    this.deviceMonitoringService = deviceMonitoringService;
    this.cameraService = cameraService;
  }

  @PostMapping("/monitoring")
  @Operation(summary = "모니터링 정보 수집", description = """
      디바이스로부터 모니터링 정보를 수집합니다.

      **기능:**
      - 디바이스 상태 정보 수집
      - 시스템 리소스 모니터링
      - 성능 지표 수집
      - 카메라 연결 상태 업데이트

      **수집 정보:**
      - 평균 프레임 캡쳐 성공률
      - 평균 처리 시간
      - 카메라 목록 (연결된 카메라의 UUID)
      - 평균 화재 감지 처리 시간
      - 평균 비식별화 처리 시간
      - 타임스탬프

      **권한:**
      - 디바이스 토큰 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "모니터링 정보 수집 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "401", description = "인증 실패 (CODE_03: 토큰 오류)")
  })
  public ResponseMonitoringDto collectMonitoringData(
      HttpServletRequest request,
      @Valid @RequestBody RequestMonitoringDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("monitoring data validation error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // Log received monitoring data
    try {
      com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
      com.fasterxml.jackson.databind.ObjectWriter writer = mapper.writerWithDefaultPrettyPrinter();
      
      // Create a simplified log object
      java.util.Map<String, Object> logData = new java.util.HashMap<>();
      logData.put("timestamp", dto.getTimestamp() != null ? dto.getTimestamp().toString() : null);
      logData.put("avgFrameCaptureSuccessRate", dto.getAvgFrameCaptureSuccessRate());
      logData.put("avgProcessingTimeMs", dto.getAvgProcessingTimeMs());
      logData.put("avgFireDetectionTimeMs", dto.getAvgFireDetectionTimeMs());
      logData.put("avgAnonymizationTimeMs", dto.getAvgAnonymizationTimeMs());
      logData.put("connectedCameraCount", dto.getCameras() != null ? dto.getCameras().size() : 0);
      logData.put("aiBoxVersion", dto.getAiBoxVersion());
      logData.put("detectionApiVersion", dto.getDetectionApiVersion());
      
      if (dto.getAdditionalMetrics() != null) {
        java.util.Map<String, Object> additionalMetrics = new java.util.HashMap<>();
        RequestMonitoringDto.AdditionalMetrics metrics = dto.getAdditionalMetrics();
        additionalMetrics.put("totalCamerasMonitored", metrics.getTotalCamerasMonitored());
        additionalMetrics.put("totalCaptureAttempts", metrics.getTotalCaptureAttempts());
        additionalMetrics.put("totalSuccessfulCaptures", metrics.getTotalSuccessfulCaptures());
        additionalMetrics.put("totalProcessedFrames", metrics.getTotalProcessedFrames());
        additionalMetrics.put("totalDuplicateImages", metrics.getTotalDuplicateImages());
        additionalMetrics.put("totalFilteredBySize", metrics.getTotalFilteredBySize());
        additionalMetrics.put("avgFilteringRate", metrics.getAvgFilteringRate());
        additionalMetrics.put("cameraStatsCount", metrics.getCameraStats() != null ? metrics.getCameraStats().size() : 0);
        logData.put("additionalMetrics", additionalMetrics);
      }
      
      log.info("=== MONITORING DATA RECEIVED ===\n{}", writer.writeValueAsString(logData));
      
    } catch (Exception e) {
      log.error("Failed to log monitoring data", e);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    UUID deviceId = UUID.fromString(request.getAttribute("deviceId").toString());

    log.warn("Processing monitoring data - Client: {}, Device: {}", clientId, deviceId);
    Device device = deviceService.getDeviceById(deviceId);
    
    // 연결 상태 및 버전 정보 업데이트 (모니터링 데이터가 왔다는 것은 연결되어 있다는 의미)
    try {
      deviceService.updateDeviceVersionsAndStatus(deviceId, dto.getAiBoxVersion(), dto.getDetectionApiVersion());
      log.info("Updated device status to CONNECTED and versions - AI Box: {}, Detection API: {}", 
          dto.getAiBoxVersion(), dto.getDetectionApiVersion());
    } catch (FireScoutError e) {
      log.error("Failed to update device status and versions", e);
      throw e;
    }
    
    // 2025-02-19: 카메라 상태 업데이트 제거
    // - /devices/config API에서 status 관리하도록 변경
    // - /monitoring API의 cameras 필드 해석 불일치 문제 해결
    // cameraService.updateCameraStatusByMonitoring(device, dto.getCameras());
    
    DeviceMonitoring savedMonitoring = deviceMonitoringService.saveMonitoringData(device, dto);

    return new ResponseMonitoringDto("Monitoring data saved successfully", savedMonitoring.getDevice().getId());
  }
}