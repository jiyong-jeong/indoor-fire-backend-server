package com.alchera.indoor_fire.dto.response.internal.device;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminDeviceDto extends BaseResponse {
  
  @Schema(description = "Device ID")
  private UUID id;
  
  @Schema(description = "Client ID") 
  private UUID clientId;
  
  @Schema(description = "Device 이름")
  private String name;
  
  @Schema(description = "Device 설명")
  private String description;
  
  @Schema(description = "생성일")
  private LocalDateTime createdAt;
  
  @Schema(description = "수정일")
  private LocalDateTime updatedAt;
  
  @Schema(description = "활성 상태")
  private Boolean isActive;
  
  @Schema(description = "VLM 우회 여부")
  private Boolean isVlmBypass;
  
  @Schema(description = "캡쳐 이미지 업로드 여부")
  private Boolean isCapturedImageUpload;
  
  @Schema(description = "이미지 캡쳐 인터벌")
  private Integer imageCaptureInterval;
  
  @Schema(description = "추론 우회 여부")
  private Boolean isInferenceBypass;
  
  @Schema(description = "비식별화 우회 여부")
  private Boolean isAnonymizationBypass;
  
  @Schema(description = "화재 임계값")
  private Float fireThreshold;
  
  @Schema(description = "연기 임계값")
  private Float smokeThreshold;
  
  @Schema(description = "사람 임계값")
  private Float personThreshold;
  
  @Schema(description = "플레이트 임계값")
  private Float plateThreshold;
  
  @Schema(description = "접속 IP")
  private String accessIp;
  
  @Schema(description = "접속 이름")
  private String accessName;
  
  @Schema(description = "접속 비밀번호")
  private String accessPassword;
  
  @Schema(description = "디바이스 작업 디렉토리 경로")
  private String deviceWorkingDirectoryPath;
  
  @Schema(description = "AI Box 버전")
  private String aiBoxVersion;
  
  @Schema(description = "AI Box 업데이트 시간")
  private LocalDateTime aiBoxUpdatedAt;
  
  @Schema(description = "Detection API 서비스 버전")
  private String detectionApiServiceVersion;
  
  @Schema(description = "Detection API 서비스 업데이트 시간")
  private LocalDateTime detectionApiServiceUpdatedAt;

  public ResponseGetAdminDeviceDto() {
  }

  public ResponseGetAdminDeviceDto(Device device) {
    this.id = device.getId();
    this.clientId = device.getClient() != null ? device.getClient().getId() : null;
    this.name = device.getName();
    this.description = device.getDescription();
    this.createdAt = device.getCreatedAt();
    this.updatedAt = device.getUpdatedAt();
    // AI Box heartbeat 끊김(connectionStatus=FAILED)은 프론트에 비활성으로 표시. DB isActive 는 운영 플래그로 보존.
    this.isActive = device.getConnectionStatus() == com.alchera.indoor_fire.database.types.ConnectionStatus.FAILED
        ? Boolean.FALSE
        : device.getIsActive();
    this.isVlmBypass = device.getIsVlmBypass();
    this.isCapturedImageUpload = device.getIsCapturedImageUpload();
    this.imageCaptureInterval = device.getImageCaptureInterval();
    this.isInferenceBypass = device.getIsInferenceBypass();
    this.isAnonymizationBypass = device.getIsAnonymizationBypass();
    this.fireThreshold = device.getFireThreshold();
    this.smokeThreshold = device.getSmokeThreshold();
    this.personThreshold = device.getPersonThreshold();
    this.plateThreshold = device.getPlateThreshold();
    this.accessIp = device.getAccessIp();
    this.accessName = device.getAccessName();
    this.accessPassword = device.getAccessPassword();
    this.deviceWorkingDirectoryPath = device.getDeviceWorkingDirectoryPath();
    this.aiBoxVersion = device.getAiBoxVersion();
    this.aiBoxUpdatedAt = device.getAiBoxUpdatedAt();
    this.detectionApiServiceVersion = device.getDetectionApiServiceVersion();
    this.detectionApiServiceUpdatedAt = device.getDetectionApiServiceUpdatedAt();
  }
}