package com.alchera.indoor_fire.database.custom;

import java.time.LocalDateTime;

import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.types.PositionInfo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CustomEventDto {
  private String id;
  private String deviceId;
  private LocalDateTime eventTime;
  private String cameraId;
  private String cameraName;
  private LocalDateTime cameraCreatedAt;
  private PositionInfo positionInfo;
  private Boolean isChecked;
  private Boolean isDemoMode;

  public CustomEventDto(Event event, Boolean isChecked) {
    this.id = event.getId().toString();
    this.deviceId = event.getDevice().getId().toString();
    this.cameraId = event.getCamera().getId().toString();
    this.positionInfo = event.getCamera().getPositionInfo();
    this.cameraName = event.getCamera().getName();
    this.eventTime = event.getEventTime();
    this.cameraCreatedAt = event.getCamera().getCreatedAt();
    this.isChecked = isChecked;
    this.isDemoMode = event.getIsDemoMode();
  }
}
