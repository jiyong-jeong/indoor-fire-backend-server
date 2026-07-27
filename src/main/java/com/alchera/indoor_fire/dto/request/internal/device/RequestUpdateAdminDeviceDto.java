package com.alchera.indoor_fire.dto.request.internal.device;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;
import com.alchera.indoor_fire.database.types.ConnectionStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateAdminDeviceDto {
  @Schema(description = "Device ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID id;

  @Schema(description = "Device 이름", example = "123e4567-e89b-12d3-a456-426614174000")
  private String name;

  @Schema(description = "Device 상세정보", example = "Device1 설명")
  private String description;

  @Schema(description = "디바이스 활성화 여부", example = "true")
  private Boolean isActive;

  @Schema(description = "VLM bypass 여부", example = "false")
  private Boolean isVlmBypass;

  @Schema(description = "캡처된 이미지 업로드 여부", example = "false")
  private Boolean isCapturedImageUpload;

  @Schema(description = "추론 bypass 여부", example = "false")
  private Boolean isInferenceBypass;

  @Schema(description = "비식별화 우회 여부", example = "false")
  private Boolean isAnonymizationBypass;

  @Schema(description = "화재 감지 임계값", example = "0.5")
  private Float fireThreshold;

  @Schema(description = "연기 감지 임계값", example = "0.5")
  private Float smokeThreshold;

  @Schema(description = "사람 감지 임계값", example = "0.5")
  private Float personThreshold;

  @Schema(description = "플레이트 감지 임계값", example = "0.5")
  private Float plateThreshold;

  @Schema(description = "이미지 캡쳐 인터벌(초 단위, 1~60)", example = "10")
  private Integer imageCaptureInterval;

  @Schema(description = "접속 IP", example = "192.0.2.100")
  private String accessIp;

  @Schema(description = "접속 이름", example = "admin")
  private String accessName;

  @Schema(description = "접속 비밀번호", example = "password123")
  private String accessPassword;

  @Schema(description = "디바이스 작업 디렉토리 경로", example = "/home/device/work")
  private String deviceWorkingDirectoryPath;

  @Schema(description = "AI Box 버전", example = "1.0.0")
  private String aiBoxVersion;

  @Schema(description = "AI Box 업데이트 시간", example = "2024-01-01T00:00:00")
  private String aiBoxUpdatedAt;

  @Schema(description = "AI Box 업데이트 시작 시간", example = "2024-01-01T00:00:00")
  private String aiBoxCreatedAt;

  @Schema(description = "Detection API 서비스 버전", example = "2.0.0")
  private String detectionApiServiceVersion;

  @Schema(description = "Detection API 서비스 업데이트 시간", example = "2024-01-01T00:00:00")
  private String detectionApiServiceUpdatedAt;

  @Schema(description = "Detection API 서비스 업데이트 시작 시간", example = "2024-01-01T00:00:00")
  private String detectionApiServiceCreatedAt;
  
  @Schema(description = "연결 상태 (CONNECTED, FAILED, UNKNOWN)", example = "CONNECTED")
  private ConnectionStatus connectionStatus;

  @Schema(description = "디바이스 생성 시간", example = "2024-01-01T00:00:00")
  private String createdAt;

  public RequestUpdateAdminDeviceDto() {
    super();
  }

  public RequestUpdateAdminDeviceDto(
      UUID id, String name, String description, String createdAt, String updatedAt, Boolean isActive,
      Boolean isVlmBypass, Boolean isCapturedImageUpload, Boolean isInferenceBypass, Boolean isAnonymizationBypass,
      Float fireThreshold, Float smokeThreshold, Float personThreshold, Float plateThreshold,
      Integer imageCaptureInterval, String accessIp, String accessName, String accessPassword,
      String deviceWorkingDirectoryPath,
      String aiBoxVersion, String aiBoxUpdatedAt, String aiBoxCreatedAt,
      String detectionApiServiceVersion, String detectionApiServiceUpdatedAt, String detectionApiServiceCreatedAt) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.createdAt = createdAt;
    this.isActive = isActive;
    this.isVlmBypass = isVlmBypass;
    this.isCapturedImageUpload = isCapturedImageUpload;
    this.isInferenceBypass = isInferenceBypass;
    this.isAnonymizationBypass = isAnonymizationBypass;
    this.fireThreshold = fireThreshold;
    this.smokeThreshold = smokeThreshold;
    this.personThreshold = personThreshold;
    this.plateThreshold = plateThreshold;
    this.imageCaptureInterval = imageCaptureInterval;
    this.accessIp = accessIp;
    this.accessName = accessName;
    this.accessPassword = accessPassword;
    this.deviceWorkingDirectoryPath = deviceWorkingDirectoryPath;
    this.aiBoxVersion = aiBoxVersion;
    this.aiBoxUpdatedAt = aiBoxUpdatedAt;
    this.aiBoxCreatedAt = aiBoxCreatedAt;
    this.detectionApiServiceVersion = detectionApiServiceVersion;
    this.detectionApiServiceUpdatedAt = detectionApiServiceUpdatedAt;
    this.detectionApiServiceCreatedAt = detectionApiServiceCreatedAt;
  }
}