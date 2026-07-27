package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetDemoModeCamerasDto {
  @Schema(description = "디바이스 ID (특정 디바이스의 데모 카메라만 조회, 우선순위 1)", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID deviceId;

  @Schema(description = "클라이언트 ID (특정 클라이언트의 모든 디바이스에서 데모 카메라 조회, 우선순위 2)", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID clientId;
}