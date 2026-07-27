package com.alchera.indoor_fire.database.custom;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecentEventDto {
  private UUID uuid;
  private String id;
  private Device device;
  private LocalDateTime eventTime;
  private String imagePath;

  public Event getEvent() {
    Event event = new Event();
    event.setId(this.uuid);
    event.setDevice(this.device);
    event.setEventTime(this.eventTime);
    event.setImagePath(this.imagePath);

    return event;
  }

  public RecentEventDto(Event event) {
    this.uuid = event.getId();
    this.id = ResponseIdParserUtil.parseEventId(event.getId(), event.getEventTime());
    this.device = event.getDevice();
    this.eventTime = event.getEventTime();
    this.imagePath = event.getImagePath();
  }
}