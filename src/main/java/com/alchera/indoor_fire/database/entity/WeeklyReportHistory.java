package com.alchera.indoor_fire.database.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "weekly_report_history")
public class WeeklyReportHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "client_id", nullable = false)
  private UUID clientId;

  @Column(name = "client_name", nullable = false, length = 255)
  private String clientName;

  @Column(name = "period_start", nullable = false)
  private LocalDate periodStart;

  @Column(name = "period_end", nullable = false)
  private LocalDate periodEnd;

  @Column(name = "recipient_count", nullable = false)
  private Integer recipientCount = 0;

  @Column(name = "subject", length = 500)
  private String subject;

  @Column(name = "attachment_name", length = 500)
  private String attachmentName;

  @Column(name = "total_cameras")
  private Integer totalCameras;

  @Column(name = "weekly_detection_count")
  private Long weeklyDetectionCount;

  @Column(name = "weekly_self_action_count")
  private Long weeklySelfActionCount;

  @Enumerated(EnumType.STRING)
  @Column(name = "report_status", length = 20)
  private ReportOverallStatus reportStatus;

  @Enumerated(EnumType.STRING)
  @Column(name = "trigger_type", nullable = false, length = 50)
  private ReportTriggerType triggerType;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private ReportSendStatus status;

  @Column(name = "error_message", columnDefinition = "TEXT")
  private String errorMessage;

  @Column(name = "sent_at", nullable = false)
  private LocalDateTime sentAt;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
  }
}
