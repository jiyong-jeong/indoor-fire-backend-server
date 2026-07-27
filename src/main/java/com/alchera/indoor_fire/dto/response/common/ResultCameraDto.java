package com.alchera.indoor_fire.dto.response.common;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.custom.RecentEventDto;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResultCameraDto {
  private UUID uuid;
  private String id;
  private String cameraName;
  private Boolean status;
  private PositionInfo positionInfo;
  private RecentEventDto recentEvent;
  private LocalDateTime createdAt;

  public ResultCameraDto(Camera camera) {
    this.uuid = camera.getId();
    this.id = ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt());
    this.cameraName = camera.getName();
    this.status = camera.getStatus();
    this.positionInfo = camera.getPositionInfo();
    this.createdAt = camera.getCreatedAt();

    if (camera.getRecentEvent() == null) {
      return;
    }
    this.recentEvent = new RecentEventDto(camera.getRecentEvent());
  }
}
