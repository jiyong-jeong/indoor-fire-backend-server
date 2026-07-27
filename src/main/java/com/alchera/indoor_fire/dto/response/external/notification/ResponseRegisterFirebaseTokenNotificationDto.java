package com.alchera.indoor_fire.dto.response.external.notification;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.DeviceType;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseRegisterFirebaseTokenNotificationDto extends BaseResponse {
  private Boolean success;
  private UUID userId;
  private UUID tokenId;
  private String token;
  private DeviceType deviceType;
}
