package com.alchera.indoor_fire.dto.response.internal.device;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Getter
@Setter
@Slf4j
public class ResponseCreateAdminDeviceDto extends BaseResponse {
  private UUID id;
  private UUID clientId;
  private String name;
  private String description;
  private String createdAt;
  private String updatedAt;
  private Boolean isActive;

  public ResponseCreateAdminDeviceDto(Device device) {
    log.info("device: {}", device);
    log.info("client: {}", device.getClient());
    this.id = device.getId();
    this.clientId = device.getClient().getId();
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