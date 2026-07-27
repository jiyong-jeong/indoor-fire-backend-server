package com.alchera.indoor_fire.dto.request.external.notification;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSendFirebasePushNotificationByClientDto {
  @Schema(description = "고객 ID")
  private UUID clientId; // 고객 ID

  @Schema(description = "알림 제목")
  private String title; // 알림 제목

  @Schema(description = "알림 내용")
  private String body; // 알림 내용
}
