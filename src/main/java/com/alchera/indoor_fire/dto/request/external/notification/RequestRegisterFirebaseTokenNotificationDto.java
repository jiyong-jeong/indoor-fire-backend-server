package com.alchera.indoor_fire.dto.request.external.notification;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.DeviceType;
import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestRegisterFirebaseTokenNotificationDto {
  @Schema(description = "FCM 디바이스 토큰 ID", example = "1234-5678-1234-5678")
  private UUID tokenId;

  @Schema(description = "FCM 유저 ID", example = "1234-5678-1234-5678")
  @NotNull
  private UUID userId;

  @Schema(description = "FCM 디바이스 토큰 Value", example = "1234-5678-1234-5678")
  @NotNull
  private String token;

  @Schema(description = "디바이스 타입", example = "ANDROID, IOS, WEB 중 하나")
  @NotNull
  private DeviceType deviceType;
}
