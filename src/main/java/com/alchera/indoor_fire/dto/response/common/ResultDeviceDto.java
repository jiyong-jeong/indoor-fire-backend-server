package com.alchera.indoor_fire.dto.response.common;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.ConnectionStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResultDeviceDto {
  UUID deviceId;
  UUID clientId;
  String name;
  String description;
  Boolean isActive;
  Boolean isVlmBypass;
  Boolean isCapturedImageUpload;
  Boolean isInferenceBypass;
  Boolean isAnonymizationBypass;
  Float fireThreshold;
  Float smokeThreshold;
  Float personThreshold;
  Float plateThreshold;
  String accessIp;
  String accessName;
  String accessPassword;
  String deviceWorkingDirectoryPath;
  String aiBoxVersion;
  String aiBoxUpdatedAt;
  String detectionApiServiceVersion;
  String detectionApiServiceUpdatedAt;
  String createdAt;
  String updatedAt;
  ConnectionStatus connectionStatus;

  public ResultDeviceDto(Device device) {
    this.deviceId = device.getId();
    this.clientId = device.getClient().getId();
    this.name = device.getName();
    this.description = device.getDescription();
    this.createdAt = device.getCreatedAt().toString();
    this.updatedAt = device.getUpdatedAt().toString();
    // AI Box heartbeat 끊김(connectionStatus=FAILED)은 프론트에 비활성으로 표시. DB isActive 는 운영 플래그로 보존.
    this.isActive = device.getConnectionStatus() == ConnectionStatus.FAILED
        ? Boolean.FALSE
        : device.getIsActive();
    this.isVlmBypass = device.getIsVlmBypass();
    this.isCapturedImageUpload = device.getIsCapturedImageUpload();
    this.isInferenceBypass = device.getIsInferenceBypass() != null ? device.getIsInferenceBypass() : false;
    this.isAnonymizationBypass = device.getIsAnonymizationBypass();
    this.fireThreshold = device.getFireThreshold() != null ? device.getFireThreshold().floatValue() : null;
    this.smokeThreshold = device.getSmokeThreshold() != null ? device.getSmokeThreshold().floatValue() : null;
    this.personThreshold = device.getPersonThreshold() != null ? device.getPersonThreshold().floatValue() : null;
    this.plateThreshold = device.getPlateThreshold() != null ? device.getPlateThreshold().floatValue() : null;
    this.accessIp = device.getAccessIp();
    this.accessName = device.getAccessName();
    this.accessPassword = maskPassword(device.getAccessPassword());
    this.deviceWorkingDirectoryPath = device.getDeviceWorkingDirectoryPath();
    this.aiBoxVersion = device.getAiBoxVersion();
    this.aiBoxUpdatedAt = device.getAiBoxUpdatedAt() != null ? device.getAiBoxUpdatedAt().toString() : null;
    this.detectionApiServiceVersion = device.getDetectionApiServiceVersion();
    this.detectionApiServiceUpdatedAt = device.getDetectionApiServiceUpdatedAt() != null ? device.getDetectionApiServiceUpdatedAt().toString() : null;
    this.connectionStatus = device.getConnectionStatus();
  }

  private String maskPassword(String password) {
    if (password == null || password.isEmpty()) {
      return password;
    }
    return "****";
  }
}