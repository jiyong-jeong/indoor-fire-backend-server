package com.alchera.indoor_fire.dto.response.external.event;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.custom.CustomEventDto;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResultEventDto {
  @Schema(description = "Event ID", example = "1")
  private UUID uuid;

  @Schema(description = "Event 정보 ID", example = "1")
  private String id;

  @Schema(description = "Account 정보 ID", example = "1")
  private UUID accountId;

  @Schema(description = "Camera 정보 ID", example = "1")
  private UUID cameraUUID;

  @Schema(description = "Camera 정보 ID", example = "1")
  private String cameraId;

  @Schema(description = "Camera 이름", example = "Camera1")
  private String cameraName;

  @Schema(description = "Camera 위치 정보")
  private PositionInfo positionInfo;

  @Schema(description = "Event 시간", example = "2021-07-01T00:00:00Z")
  private LocalDateTime eventTime;

  private Boolean isChecked;

  @Schema(description = "시연(데모) 중 발생한 이벤트인지 여부", example = "false")
  private Boolean isDemoMode;

  public ResultEventDto(Event event, Boolean isChecked) {
    this.uuid = event.getId();
    this.id = ResponseIdParserUtil.parseEventId(event.getId(), event.getEventTime());
    this.accountId = event.getDevice().getId();
    this.cameraUUID = event.getCamera().getId();
    this.cameraId = ResponseIdParserUtil.parseCameraId(event.getCamera().getId(), event.getCamera().getCreatedAt());
    this.eventTime = event.getEventTime();
    this.isChecked = isChecked;
    this.cameraName = event.getCamera().getName();
    this.positionInfo = event.getCamera().getPositionInfo();
    this.isDemoMode = event.getIsDemoMode();
  }

  public ResultEventDto(CustomEventDto customEventDto) {
    this.uuid = UUID.fromString(customEventDto.getId());
    this.id = ResponseIdParserUtil.parseEventId(UUID.fromString(customEventDto.getId()),
        customEventDto.getEventTime());
    this.accountId = UUID.fromString(customEventDto.getDeviceId());
    this.cameraUUID = UUID.fromString(customEventDto.getCameraId());
    this.cameraId = ResponseIdParserUtil.parseCameraId(UUID.fromString(customEventDto.getCameraId()),
        customEventDto.getCameraCreatedAt());
    this.eventTime = customEventDto.getEventTime();
    this.cameraName = customEventDto.getCameraName();
    this.positionInfo = customEventDto.getPositionInfo();
    this.isChecked = customEventDto.getIsChecked();
    this.isDemoMode = customEventDto.getIsDemoMode();
  }
}
