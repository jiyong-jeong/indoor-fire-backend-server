package com.alchera.indoor_fire.dto.request.internal.device;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestCreateAdminDeviceDto {

  @Schema(description = "Client ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID clientId;

  @Schema(description = "Device 이름, 호스트 이름", example = "Device1")
  @NotNull
  private String name;

  @NotNull
  @Schema(description = "Device 설명, 상세 정보", example = "Device1 설명")
  private String description;

  @Schema(description = "화재 감지 임계값, 화재 감지 민감도", example = "0.1")
  private Float fireThreshold;

  @Schema(description = "연기 감지 임계값, 연기 감지 민감도", example = "0.1")
  private Float smokeThreshold;

  @Schema(description = "사람 감지 임계값", example = "0.1")
  private Float personThreshold;

  @Schema(description = "플레이트 감지 임계값", example = "0.1")
  private Float plateThreshold;

  @Schema(description = "Device 상태(동작 여부)", example = "true")
  private Boolean isActive;

  @Schema(description = "캡쳐 이미지 업로드 여부, 이미지 캡처", example = "false")
  private Boolean isCapturedImageUpload;

  @Schema(description = "이미지 캡쳐 인터벌(초 단위, 1~60)", example = "10")
  private Integer imageCaptureInterval;

  @Schema(description = "VLM 인퍼런싱 여부", example = "false")
  private Boolean isVlmBypass;

  @Schema(description = "YOLO 인퍼런싱 여부, YOLO 분석 여부", example = "false")
  private Boolean isInferenceBypass;

  @Schema(description = "비식별화 여부", example = "false")
  private Boolean isAnonymizationBypass;

  @Schema(description = "AI Box IP 주소, IP 정보", example = "192.0.2.100")
  @NotNull
  private String accessIp;

  @Schema(description = "AI Box 접근 사용자명", example = "admin")
  private String accessName;

  @Schema(description = "AI Box 접근 비밀번호", example = "password123")
  private String accessPassword;
}