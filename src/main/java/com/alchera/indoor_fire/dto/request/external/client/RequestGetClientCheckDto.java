package com.alchera.indoor_fire.dto.request.external.client;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetClientCheckDto {
  @Schema(description = "Client name", example = "Client Name")
  private String name;
}
