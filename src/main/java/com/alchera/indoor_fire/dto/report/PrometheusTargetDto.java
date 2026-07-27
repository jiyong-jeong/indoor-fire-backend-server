package com.alchera.indoor_fire.dto.report;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrometheusTargetDto {

  // Prometheus 가 알려주는 target 정보
  private String job;
  private String instance;
  private String health;             // "up" | "down" | "unknown"
  private String scrapeUrl;
  private String scrapePool;
  private String lastScrape;         // ISO timestamp
  private Double lastScrapeDurationSec;
  private String lastError;

  // 직전 7일 평균 리소스 사용률 (DeviceResourceStatus 와 동일 계산식)
  private Double cpu;            // %
  private Double mem;            // %
  private String memUsage;       // "X.XX GiB"
  private String memTotal;       // "X.XX GiB"
  private Double storage;        // %
  private String storageTotal;   // "X.XX GiB"

  // "normal" | "caution" | "warning" — ReportStatusCalculator.resolveHwStatus
  private String status;

  // DB 매핑 — Device.prometheusJob 과 매칭되면 채워지고, 아니면 null
  private UUID linkedClientId;
  private String linkedClientName;
  private UUID linkedDeviceId;
  private String linkedDeviceName;

  /** linkedDeviceId 가 있으면 true (DB 에 등록된 job), 없으면 orphan */
  public boolean isLinked() {
    return linkedDeviceId != null;
  }
}
