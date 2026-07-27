package com.alchera.indoor_fire.dto.request.external.notification;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSendFirebasePushNotifiactionAllDto {
  private String title;
  private String body;
}
