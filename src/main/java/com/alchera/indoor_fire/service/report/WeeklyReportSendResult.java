package com.alchera.indoor_fire.service.report;

import java.time.LocalDateTime;

import com.alchera.indoor_fire.database.types.ReportSendStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class WeeklyReportSendResult {
  private ReportSendStatus status;
  private String errorMessage;
  private String subject;
  private String attachmentName;
  private LocalDateTime sentAt;
}
