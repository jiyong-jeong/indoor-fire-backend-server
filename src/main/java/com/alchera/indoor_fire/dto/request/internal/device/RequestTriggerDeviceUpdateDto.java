package com.alchera.indoor_fire.dto.request.internal.device;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestTriggerDeviceUpdateDto {

  @Schema(description = "Device ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID deviceId;
}