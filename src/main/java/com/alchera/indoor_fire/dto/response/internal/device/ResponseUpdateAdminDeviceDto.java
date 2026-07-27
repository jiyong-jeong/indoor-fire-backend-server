package com.alchera.indoor_fire.dto.response.internal.device;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseUpdateAdminDeviceDto extends BaseResponse {
  private UUID id;
  private String name;
  private String description;
  private String createdAt;
  private String updatedAt;
  private Boolean isActive;

  public ResponseUpdateAdminDeviceDto() {
    super();
  }

  public ResponseUpdateAdminDeviceDto(
      Device device) {
    this.id = device.getId();
    this.name = device.getName();
    this.description = device.getDescription();
    this.createdAt = device.getCreatedAt().toString();
    this.updatedAt = device.getUpdatedAt().toString();
    // AI Box heartbeat 끊김(connectionStatus=FAILED)은 프론트에 비활성으로 표시. DB isActive 는 운영 플래그로 보존.
    this.isActive = device.getConnectionStatus() == com.alchera.indoor_fire.database.types.ConnectionStatus.FAILED
        ? Boolean.FALSE
        : device.getIsActive();
  }

}