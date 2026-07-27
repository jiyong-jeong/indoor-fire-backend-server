package com.alchera.indoor_fire.dto.threshold;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AutoThresholdHistoryDto {
  private UUID id;
  private UUID cameraId;
  private UUID deviceId;
  private UUID clientId;
  private String cameraName;
  private Double beforeThreshold;
  private Double afterThreshold;
  private ThresholdChangeSource changeSource;
  private Boolean reachedMax;
  private LocalDateTime adjustedAt;
  private LocalDateTime createdAt;

  public static AutoThresholdHistoryDto from(AutoThresholdHistory h) {
    return AutoThresholdHistoryDto.builder()
        .id(h.getId())
        .cameraId(h.getCameraId())
        .deviceId(h.getDeviceId())
        .clientId(h.getClientId())
        .cameraName(h.getCameraName())
        .beforeThreshold(h.getBeforeThreshold())
        .afterThreshold(h.getAfterThreshold())
        .changeSource(h.getChangeSource())
        .reachedMax(h.getReachedMax())
        .adjustedAt(h.getAdjustedAt())
        .createdAt(h.getCreatedAt())
        .build();
  }
}
