package com.alchera.indoor_fire.dto.request.external.camera;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetCameraDto {
  @Schema(description = "Camera 정보 ID", example = "1")
  private UUID id;
}
