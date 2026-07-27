package com.alchera.indoor_fire.dto.request.external.client;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetClientDto {
  @Schema(description = "Client id", example = "00000000-0000-0000-0000-000000000000")
  private UUID id;
}
