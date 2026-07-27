package com.alchera.indoor_fire.dto.response.external.event;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetEventDetailDto extends BaseResponse {
  private UUID uuid;
  private String id;
  private String cameraId;
  private UUID cameraUUID;
  private LocalDateTime eventTime;
  private UUID accountId;
  private String cameraName;
  private PositionInfo positionInfo;
  private Boolean isChecked;
  private String base64Image;
  private String fileName;

  public ResponseGetEventDetailDto(Event event, Boolean isChecked, String base64Image, String fileName) {
    this.uuid = event.getId();
    this.id = ResponseIdParserUtil.parseEventId(event.getId(), event.getEventTime());
    this.cameraUUID = event.getCamera().getId();
    this.cameraId = ResponseIdParserUtil.parseCameraId(event.getCamera().getId(), event.getCamera().getCreatedAt());
    this.eventTime = event.getEventTime();
    this.accountId = event.getDevice().getId();
    this.cameraName = event.getCamera().getName();
    this.positionInfo = event.getCamera().getPositionInfo();
    this.isChecked = isChecked;
    this.base64Image = base64Image == null ? "" : base64Image;
    this.fileName = fileName == null ? "" : fileName;
  }
}
