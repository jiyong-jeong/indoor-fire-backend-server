package com.alchera.indoor_fire.dto.request.internal.device;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestCreateAdminDeviceTokenDto {
  @NotNull
  @Schema(description = "발행할 디바이스", example = "발행할 디바이스")
  private String deviceId;
}