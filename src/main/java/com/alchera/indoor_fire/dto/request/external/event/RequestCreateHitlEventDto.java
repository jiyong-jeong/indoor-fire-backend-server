package com.alchera.indoor_fire.dto.request.external.event;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class RequestCreateHitlEventDto {

  @Schema(description = "HITL ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID hitlId;

  @Schema(description = "Send Notification or not", example = "true")
  @NotNull
  private Boolean sendNotification;
}