package com.alchera.indoor_fire.dto.request.external.camera;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestRegisterCameraImageDto {
  @Schema(description = "Camera ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID cameraId;
}
