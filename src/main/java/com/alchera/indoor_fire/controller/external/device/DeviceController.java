package com.alchera.indoor_fire.controller.external.device;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.config.DemoModeConfig;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.device.RequestUpdateDeviceConfigDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.device.ResponseGetDeviceSyncDto;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.camera.CameraConfigMemoryService;
import com.alchera.indoor_fire.service.device.DeviceService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@Slf4j
public class DeviceController {

  private final DeviceService deviceService;
  private final CameraService cameraService;
  private final CameraConfigMemoryService cameraConfigMemoryService;
  private final DemoModeConfig demoModeConfig;

  public DeviceController(DeviceService deviceService, CameraService cameraService,
      CameraConfigMemoryService cameraConfigMemoryService, DemoModeConfig demoModeConfig) {
    this.deviceService = deviceService;
    this.cameraService = cameraService;
    this.cameraConfigMemoryService = cameraConfigMemoryService;
    this.demoModeConfig = demoModeConfig;
  }

  @GetMapping("/devices/config")
  public ResponseGetDeviceSyncDto getDeviceConfig(HttpServletRequest request) throws FireScoutError {

    log.info("Device sync response");
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    UUID deviceId = UUID.fromString(request.getAttribute("deviceId").toString());

    log.info("Client ID: {}, Device ID: {}", clientId, deviceId);
    Device device = deviceService.getDeviceById(deviceId);
    Client client = device.getClient();

    log.info("Client ID: {}, Device ID: {}", client.getId(), device.getId());
    if (client.getId().equals(clientId) == false) {
      log.error("Client ID mismatch: clientId={}, deviceId={}", clientId, deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // 해당 디바이스의 카메라 목록 조회
    List<Camera> cameraList = cameraService.getCameraByDevice(deviceId, 0, Integer.MAX_VALUE).getContent();

    return ResponseGetDeviceSyncDto.fromDevice(device, cameraList);
  }

  @PostMapping("/devices/config")
  public ResponseGetDeviceSyncDto updateDeviceConfig(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateDeviceConfigDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    log.info("Device config update request");
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    UUID deviceId = UUID.fromString(request.getAttribute("deviceId").toString());

    log.info("Client ID: {}, Device ID: {}", clientId, deviceId);
    Device device = deviceService.getDeviceById(deviceId);
    Client client = device.getClient();

    log.info("Client ID: {}, Device ID: {}", client.getId(), device.getId());
    if (client.getId().equals(clientId) == false) {
      log.error("Client ID mismatch: clientId={}, deviceId={}", clientId, deviceId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // AI Box 가 살아있다는 증거. DB 의 last_config_at 갱신 + (필요 시) FAILED → CONNECTED 복구.
    // DeviceHeartbeatService 스케줄러가 이 값을 기준으로 dead AI Box 를 골라낸다.
    deviceService.recordConfigHeartbeat(deviceId);
    deviceService.markConnected(deviceId);

    // 받은 카메라 정보 로깅 (uuid가 key, 나머지가 value인 Map)
    List<Map<String, String>> camerasData = dto.getCameras();
    log.info("Received {} camera configurations", camerasData.size());

    for (Map<String, String> cameraData : camerasData) {
      // uuid가 key인 경우 처리
      for (Map.Entry<String, String> entry : cameraData.entrySet()) {
        String cameraUuid = entry.getKey();
        String cameraValue = entry.getValue();
        log.info("Camera UUID: {}, Value: {}", cameraUuid, cameraValue);

        try {
          UUID cameraId = UUID.fromString(cameraUuid);
          cameraConfigMemoryService.updateCameraProcessedTime(cameraId, cameraValue);
          log.info("Successfully updated camera {} processed time in memory", cameraId);
        } catch (IllegalArgumentException e) {
          log.error("Invalid camera UUID format: {}", cameraUuid, e);
        }
      }
    }

    List<Camera> allCameraList = cameraService.getCameraByDevice(deviceId, 0, Integer.MAX_VALUE).getContent();
    // 클라이언트가 데모 모드인지 확인
    if (client.getIsDemoMode() != null && client.getIsDemoMode()) {
      // 데모 모드: 데모 카메라만 조회하여 특별한 설정으로 반환
      // 추가로 실제로 device 에 설정된 값도 업데이트 ( 예: interval, isInferenceBypass 등) - 데모
      // 모드에서도 디바이스 설정을 유지하도록
      // device.setImageCaptureInterval(1); // 1초로 고정
      // device.setIsVlmBypass(true);
      // device.setIsInferenceBypass(true);
      // device.setIsAnonymizationBypass(true);
      // device.setIsCapturedImageUpload(true);
      // device database 에 업데이트 (실제 디바이스 설정도 데모 모드에 맞게 변경)
      return ResponseGetDeviceSyncDto.fromDeviceForDemo(device, allCameraList, demoModeConfig);
    } else {
      // 일반 모드: 모든 카메라 조회하여 일반 설정으로 반환
      // device.setImageCaptureInterval(10); // 예시로 일반 모드에서는 10초로 설정 (실제 로직에 맞게 조정)
      // device.setIsVlmBypass(false);
      // device.setIsInferenceBypass(false);
      // device.setIsAnonymizationBypass(false);
      // device.setIsCapturedImageUpload(false);
      return ResponseGetDeviceSyncDto.fromDevice(device, allCameraList);
    }
  }

}