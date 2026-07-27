package com.alchera.indoor_fire.dto.request.internal.device;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestDeleteAdminDeviceListDto {
  @NotEmpty(message = "Device IDs cannot be empty")
  @Size(max = 100, message = "Cannot delete more than 100 devices at once")
  private List<UUID> deviceIds;
}