package com.alchera.indoor_fire.dto.request.external.notification;

import com.alchera.indoor_fire.database.types.DeviceType;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSendFirebasePushNotificationDto {
  @Schema(description = "토큰", example = "firebase 토큰")
  private String token;

  @Schema(description = "알림 제목", example = "알림 제목")
  private String title;

  @Schema(description = "알림 내용", example = "알림 내용")
  private String body;

  // @Schema(description = "디바이스 타입", example = "ANDROID, IOS, WEB")
  private DeviceType deviceType;
}
