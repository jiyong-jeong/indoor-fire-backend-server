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
public class DeviceResourceStatusDto {
  private UUID clientId;
  private String clientName;
  private String clientDescription;

  private UUID deviceId;
  private String deviceName;
  private String prometheusJob;

  private Double cpu;            // %
  private Double mem;            // %
  private String memUsage;       // "X.XX GiB"
  private String memTotal;       // "X.XX GiB"
  private Double storage;        // %
  private String storageTotal;   // "X.XX GiB"

  // "normal" | "caution" | "warning" — ReportStatusCalculator.resolveHwStatus
  private String status;
}
