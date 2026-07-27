package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.UUID;

import com.google.firebase.internal.NonNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminCameraDto {
  @Schema(description = "Camera 정보 ID", example = "1")
  @NonNull
  private UUID id;
}
