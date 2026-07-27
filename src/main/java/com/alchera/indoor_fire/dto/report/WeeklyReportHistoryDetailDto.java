package com.alchera.indoor_fire.dto.report;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeeklyReportHistoryDetailDto {
  private WeeklyReportHistoryDto history;
  private List<WeeklyReportHistoryRecipientDto> recipients;
}
