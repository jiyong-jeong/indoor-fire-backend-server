package com.alchera.indoor_fire.dto.request.external.notification;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSendFirebasePushNotificationByUserDto {
  @Schema(description = "사용자 ID")
  private UUID userId; // 사용자 ID

  @Schema(description = "알림 제목")
  private String title; // 알림 제목

  @Schema(description = "알림 내용")
  private String body; // 알림 내용
}
