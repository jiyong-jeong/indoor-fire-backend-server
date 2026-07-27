package com.alchera.indoor_fire.dto.response.external.monitoring;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseMonitoringDto extends BaseResponse {

  @Schema(description = "응답 메시지", example = "Monitoring data received successfully")
  private String message;

  @Schema(description = "처리된 디바이스 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID deviceId;

  @Schema(description = "서버 처리 시간", example = "2024-12-18T10:30:05")
  private LocalDateTime processedAt;

  @Schema(description = "데이터 저장 상태", example = "SUCCESS")
  private String status;

  public ResponseMonitoringDto() {
    this.processedAt = LocalDateTime.now();
    this.status = "SUCCESS";
  }

  public ResponseMonitoringDto(String message) {
    this();
    this.message = message;
  }

  public ResponseMonitoringDto(String message, UUID deviceId) {
    this(message);
    this.deviceId = deviceId;
  }
}