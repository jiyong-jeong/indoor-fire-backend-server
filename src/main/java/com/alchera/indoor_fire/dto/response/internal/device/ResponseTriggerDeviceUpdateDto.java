package com.alchera.indoor_fire.dto.response.internal.device;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseTriggerDeviceUpdateDto {
  private Boolean success;
  private String message;
  private String workflowDispatchStatus;

  public ResponseTriggerDeviceUpdateDto() {
  }

  public ResponseTriggerDeviceUpdateDto(Boolean success, String message, String workflowDispatchStatus) {
    this.success = success;
    this.message = message;
    this.workflowDispatchStatus = workflowDispatchStatus;
  }
}