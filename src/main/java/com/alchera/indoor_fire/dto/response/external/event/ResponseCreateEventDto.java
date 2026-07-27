package com.alchera.indoor_fire.dto.response.external.event;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.external.inferenece.InferenceResponse;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseCreateEventDto extends BaseResponse {
  private UUID uuid;
  private String id;
  private UUID accountId;
  private UUID cameraUUID;
  private String cameraId;
  private LocalDateTime eventTime;
  private InferenceResponse inferenceResponse;

  public ResponseCreateEventDto(Event event, InferenceResponse inferenceResponse) {
    this.uuid = event.getId();
    this.id = ResponseIdParserUtil.parseEventId(event.getId(), event.getEventTime());
    this.accountId = event.getDevice().getId();
    this.cameraUUID = event.getCamera().getId();
    this.cameraId = ResponseIdParserUtil.parseCameraId(event.getCamera().getId(), event.getCamera().getCreatedAt());
    this.eventTime = event.getEventTime();
    this.inferenceResponse = inferenceResponse;
  }

  public ResponseCreateEventDto(InferenceResponse inferenceResponse) {
    this.inferenceResponse = inferenceResponse;
  }

  public ResponseCreateEventDto() {
    // 기본 생성자 - 검출 영역이 너무 작아 추론을 건너뛸 때 사용
  }

  public void setEvent(Event event) {
    this.uuid = event.getId();
    this.id = ResponseIdParserUtil.parseEventId(event.getId(), event.getEventTime());
    this.accountId = event.getDevice().getId();
    this.cameraUUID = event.getCamera().getId();
    this.cameraId = ResponseIdParserUtil.parseCameraId(event.getCamera().getId(), event.getCamera().getCreatedAt());
    this.eventTime = event.getEventTime();
  }

}
