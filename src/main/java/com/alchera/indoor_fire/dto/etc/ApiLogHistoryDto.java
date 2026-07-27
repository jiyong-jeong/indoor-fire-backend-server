package com.alchera.indoor_fire.dto.etc;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.ApiHistories;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class ApiLogHistoryDto {
  private UUID id;
  private String apiName;
  private String status;
  private String startTime;
  private String endTime;
  private String errorMessage;
  private String clientIp;
  private String method;
  private UUID clientId;
  private UUID deviceId;

  public ApiHistories toEntity() {
    ApiHistories apiHistories = new ApiHistories();
    if (this.id != null)
      apiHistories.setId(this.id);
    if (this.apiName != null)
      apiHistories.setApiName(this.apiName);
    if (this.startTime != null)
      apiHistories.setStartTime(java.time.LocalDateTime.parse(this.startTime));
    if (this.endTime != null)
      apiHistories.setEndTime(java.time.LocalDateTime.parse(this.endTime));
    if (this.status != null)
      apiHistories.setStatus(this.status);
    if (this.errorMessage != null)
      apiHistories.setErrorMessage(this.errorMessage);
    if (this.clientIp != null)
      apiHistories.setClientIp(this.clientIp);
    if (this.method != null)
      apiHistories.setMethod(this.method);
    if (this.clientId != null)
      apiHistories.setClientId(clientId);
    if (this.deviceId != null)
      apiHistories.setDeviceId(deviceId);

    return apiHistories;
  }
}
