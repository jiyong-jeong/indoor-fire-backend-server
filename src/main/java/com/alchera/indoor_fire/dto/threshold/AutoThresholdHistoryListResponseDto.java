package com.alchera.indoor_fire.dto.threshold;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AutoThresholdHistoryListResponseDto {
  private List<AutoThresholdHistoryDto> items;
  private int page;
  private int size;
  private long totalElements;
  private int totalPages;
}
