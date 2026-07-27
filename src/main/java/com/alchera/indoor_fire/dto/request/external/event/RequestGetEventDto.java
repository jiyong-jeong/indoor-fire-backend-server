package com.alchera.indoor_fire.dto.request.external.event;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetEventDto {
  // need pagination
  // private UUID accountId;
  private Integer page;
  private Integer size;
}
