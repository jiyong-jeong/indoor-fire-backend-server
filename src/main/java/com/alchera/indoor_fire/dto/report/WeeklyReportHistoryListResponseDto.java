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
public class WeeklyReportHistoryListResponseDto {
  private List<WeeklyReportHistoryDto> items;
  private int page;
  private int size;
  private long totalElements;
  private int totalPages;
}
