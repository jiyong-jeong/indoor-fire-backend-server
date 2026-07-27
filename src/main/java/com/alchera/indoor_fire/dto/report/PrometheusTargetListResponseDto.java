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
public class PrometheusTargetListResponseDto {

  private Summary summary;
  private List<PrometheusTargetDto> items;

  @Getter
  @Builder
  @AllArgsConstructor
  @NoArgsConstructor
  public static class Summary {
    private int totalTargets;
    private int upCount;
    private int downCount;
    private int unknownCount;

    /** DB device 와 매핑된 target 수 (linkedDeviceId != null) */
    private int linkedCount;

    /** DB device 에 매핑되지 않은 target 수 (Prometheus 에만 존재) */
    private int orphanCount;

    // 리소스 등급 분포 — ReportStatusCalculator.resolveHwStatus 기준
    private int normalCount;
    private int cautionCount;
    private int warningCount;
  }
}
