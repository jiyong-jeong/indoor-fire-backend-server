package com.alchera.indoor_fire.dto.response.internal.device;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.ConnectionStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResultGetAdminDeviceDto {
  
  @Schema(description = "Device ID")
  private UUID id;
  
  @Schema(description = "Device 이름")
  private String name;
  
  @Schema(description = "Device 설명")
  private String description;
  
  @Schema(description = "설치일")
  private LocalDateTime createdAt;
  
  @Schema(description = "연결 상태")
  private ConnectionStatus connectionStatus;

  public ResultGetAdminDeviceDto() {
  }

  public ResultGetAdminDeviceDto(Device device) {
    this.id = device.getId();
    this.name = device.getName();
    this.description = device.getDescription();
    this.createdAt = device.getCreatedAt();
    this.connectionStatus = device.getConnectionStatus();
  }
}