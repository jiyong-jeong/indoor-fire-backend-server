package com.alchera.indoor_fire.dto.response.internal.camera;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminCameraDto extends BaseResponse {
  UUID uuid;
  String id;
  String name;
  Boolean status;
  LocalDateTime createdAt;
  PositionInfo positionInfo;
  NetworkInfo networkInfo;
  StreamingInfo streamingInfo;
  VideoInfo videoInfo;
  String recentImagePath;
  CameraType type;
  Boolean cameraIsInference;

  // Device information
  UUID deviceId;
  String deviceName;
  String deviceDescription;
  Boolean deviceIsActive;
  String deviceAccessIp;
  Float deviceFireThreshold;
  Float deviceSmokeThreshold;
  Float devicePersonThreshold;
  Float devicePlateThreshold;
  Boolean deviceIsVlmBypass;
  Boolean deviceIsInferenceBypass;
  Boolean deviceIsAnonymizationBypass;
  Boolean deviceIsCapturedImageUpload;
  Integer deviceImageCaptureInterval;
  String deviceAiBoxVersion;
  String deviceDetectionApiServiceVersion;
  Boolean isAutoThresholdAdjustment;

  public ResponseGetAdminCameraDto(Camera camera) {
    this.uuid = camera.getId();
    this.id = ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt());
    this.name = camera.getName();
    this.status = camera.getStatus();
    this.createdAt = camera.getCreatedAt();
    this.positionInfo = camera.getPositionInfo();
    this.networkInfo = camera.getNetworkInfo();
    this.streamingInfo = camera.getStreamingInfo();
    this.videoInfo = camera.getVideoInfo();
    this.recentImagePath = camera.getRecentImagePath();
    this.type = camera.getType();
    this.isAutoThresholdAdjustment = camera.getIsAutoThresholdAdjustment();
    this.cameraIsInference = camera.getIsInference();

    // Set device information if device exists
    Device device = camera.getDevice();
    if (device != null) {
      this.deviceId = device.getId();
      this.deviceName = device.getName();
      this.deviceDescription = device.getDescription();
      this.deviceIsActive = device.getIsActive();
      this.deviceAccessIp = device.getAccessIp();
      this.deviceFireThreshold = device.getFireThreshold();
      this.deviceSmokeThreshold = device.getSmokeThreshold();
      this.devicePersonThreshold = device.getPersonThreshold();
      this.devicePlateThreshold = device.getPlateThreshold();
      this.deviceIsVlmBypass = device.getIsVlmBypass();
      this.deviceIsInferenceBypass = device.getIsInferenceBypass();
      this.deviceIsAnonymizationBypass = device.getIsAnonymizationBypass();
      this.deviceIsCapturedImageUpload = device.getIsCapturedImageUpload();
      this.deviceImageCaptureInterval = device.getImageCaptureInterval();
      this.deviceAiBoxVersion = device.getAiBoxVersion();
      this.deviceDetectionApiServiceVersion = device.getDetectionApiServiceVersion();
    }
  }
}
