package com.alchera.indoor_fire.dto.response.external.notification;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseSendFirebasePushNotificationByClientDto extends BaseResponse {
  Boolean success;
}
