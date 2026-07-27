package com.alchera.indoor_fire.dto.request.external.event;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetEventDetailsDto {
  @Schema(description = "Event ID", example = "1")
  private UUID id;
}
