package com.alchera.indoor_fire.dto.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.WeeklyReportHistory;
import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeeklyReportHistoryDto {
  private UUID id;
  private UUID clientId;
  private String clientName;
  private LocalDate periodStart;
  private LocalDate periodEnd;
  private Integer recipientCount;
  private String subject;
  private String attachmentName;
  private Integer totalCameras;
  private Long weeklyDetectionCount;
  private Long weeklySelfActionCount;
  private ReportOverallStatus reportStatus;
  private ReportTriggerType triggerType;
  private ReportSendStatus status;
  private String errorMessage;
  private LocalDateTime sentAt;
  private LocalDateTime createdAt;

  public static WeeklyReportHistoryDto from(WeeklyReportHistory h) {
    return WeeklyReportHistoryDto.builder()
        .id(h.getId())
        .clientId(h.getClientId())
        .clientName(h.getClientName())
        .periodStart(h.getPeriodStart())
        .periodEnd(h.getPeriodEnd())
        .recipientCount(h.getRecipientCount())
        .subject(h.getSubject())
        .attachmentName(h.getAttachmentName())
        .totalCameras(h.getTotalCameras())
        .weeklyDetectionCount(h.getWeeklyDetectionCount())
        .weeklySelfActionCount(h.getWeeklySelfActionCount())
        .reportStatus(h.getReportStatus())
        .triggerType(h.getTriggerType())
        .status(h.getStatus())
        .errorMessage(h.getErrorMessage())
        .sentAt(h.getSentAt())
        .createdAt(h.getCreatedAt())
        .build();
  }
}
