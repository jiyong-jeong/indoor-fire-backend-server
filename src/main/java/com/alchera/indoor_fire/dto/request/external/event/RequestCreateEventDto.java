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
public class RequestCreateEventDto {

  @Schema(description = "Camera ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID cameraId;

  @Schema(description = "Send Notification or not", example = "true")
  @NotNull
  private Boolean sendNotification;

  @Schema(description = "ByPass Inference or not", example = "false")
  private Boolean byPassInference;

  @Schema(description = "Inference Logging Data", example = "InferenceLoggingDataDto")
  private InferenceLoggingDataDto inferenceLoggingData;
}
