package com.alchera.indoor_fire.dto.notification.firebase;

import java.util.Map;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.PositionInfo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FirebasePushMessageDto {
  private String title;
  private UUID eventId;
  private PositionInfo positionInfo;

  public FirebasePushMessageDto() {
    title = "이벤트 발생";
  }

  public FirebasePushMessageDto(UUID eventId, PositionInfo positionInfo) {
    this.title = "이벤트 발생";
    this.eventId = eventId;
    this.positionInfo = positionInfo;
  }

  public String getBody() {
    String building = positionInfo.getBuilding();
    String floor = positionInfo.getFloor();
    String detail = positionInfo.getDetail();
    if (detail == null || detail.isEmpty()) {
      return building + " " + floor + "에서 화재 감지";
    } else {
      return building + " " + floor + " " + detail + "에서 화재 감지";
    }
  }

  public Map<String, String> getData() {
    Map<String, String> data = Map.of(
        "eventId", eventId.toString(),
        "building", positionInfo.getBuilding(),
        "floor", positionInfo.getFloor(),
        "detail", positionInfo.getDetail());

    return data;
  }
}
