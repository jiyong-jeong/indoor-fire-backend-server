package com.alchera.indoor_fire.dto.request.internal.device;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminDeviceListDto {
  @Schema(description = "클라이언트 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID clientId;
  
  @Schema(description = "페이지 번호 (0부터 시작)", example = "0")
  @Min(0)
  private Integer page = 0;
  
  @Schema(description = "페이지 크기", example = "10")
  @Min(1)
  @Max(100)
  private Integer size = 10;
}