package com.alchera.indoor_fire.dto.report;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.WeeklyReportHistoryRecipient;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeeklyReportHistoryRecipientDto {
  private UUID id;
  private UUID userId;
  private String email;
  private LocalDateTime createdAt;

  public static WeeklyReportHistoryRecipientDto from(WeeklyReportHistoryRecipient r) {
    return WeeklyReportHistoryRecipientDto.builder()
        .id(r.getId())
        .userId(r.getUserId())
        .email(r.getEmail())
        .createdAt(r.getCreatedAt())
        .build();
  }
}
