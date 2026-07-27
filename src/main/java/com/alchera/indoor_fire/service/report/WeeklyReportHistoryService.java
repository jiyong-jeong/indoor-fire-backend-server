package com.alchera.indoor_fire.service.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.WeeklyReportHistory;
import com.alchera.indoor_fire.database.entity.WeeklyReportHistoryRecipient;
import com.alchera.indoor_fire.database.repository.WeeklyReportHistoryRecipientRepository;
import com.alchera.indoor_fire.database.repository.WeeklyReportHistoryRepository;
import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryDetailDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryListResponseDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryRecipientDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportHistoryService {

  private static final int ERROR_MESSAGE_MAX_LENGTH = 4000;

  private final WeeklyReportHistoryRepository historyRepository;
  private final WeeklyReportHistoryRecipientRepository recipientRepository;

  @Transactional
  public WeeklyReportHistory record(
      UUID clientId,
      String clientName,
      LocalDate periodStart,
      LocalDate periodEnd,
      List<RecipientInfo> recipients,
      WeeklyReportDto reportDto,
      WeeklyReportSendResult result,
      ReportTriggerType triggerType) {

    WeeklyReportHistory history = new WeeklyReportHistory();
    history.setClientId(clientId);
    history.setClientName(clientName);
    history.setPeriodStart(periodStart);
    history.setPeriodEnd(periodEnd);
    history.setRecipientCount(recipients == null ? 0 : recipients.size());
    history.setSubject(result.getSubject());
    history.setAttachmentName(result.getAttachmentName());
    history.setTriggerType(triggerType);
    history.setStatus(result.getStatus());
    history.setErrorMessage(truncate(result.getErrorMessage()));
    history.setSentAt(result.getSentAt());

    if (reportDto != null && reportDto.getMeta() != null) {
      WeeklyReportDto.Meta meta = reportDto.getMeta();
      history.setTotalCameras(meta.getTotalCameras());
      history.setWeeklyDetectionCount(meta.getWeeklyDetectionCount());
      history.setWeeklySelfActionCount(meta.getWeeklySelfActionCount());
      history.setReportStatus(meta.getReportStatus());
    }

    try {
      WeeklyReportHistory saved = historyRepository.save(history);
      saveRecipients(saved.getId(), recipients);
      return saved;
    } catch (Exception e) {
      log.error("Failed to persist weekly report history: clientId={}, period={}~{}, status={}, err={}",
          clientId, periodStart, periodEnd, result.getStatus(), e.getMessage(), e);
      return null;
    }
  }

  private void saveRecipients(UUID historyId, List<RecipientInfo> recipients) {
    if (recipients == null || recipients.isEmpty()) {
      return;
    }
    List<WeeklyReportHistoryRecipient> rows = new ArrayList<>(recipients.size());
    for (RecipientInfo info : recipients) {
      if (info == null || info.getEmail() == null || info.getEmail().isBlank()) {
        continue;
      }
      WeeklyReportHistoryRecipient row = new WeeklyReportHistoryRecipient();
      row.setHistoryId(historyId);
      row.setUserId(info.getUserId());
      row.setEmail(info.getEmail());
      rows.add(row);
    }
    if (!rows.isEmpty()) {
      recipientRepository.saveAll(rows);
    }
  }

  private String truncate(String value) {
    if (value == null) {
      return null;
    }
    return value.length() > ERROR_MESSAGE_MAX_LENGTH
        ? value.substring(0, ERROR_MESSAGE_MAX_LENGTH)
        : value;
  }

  @Transactional(readOnly = true)
  public WeeklyReportHistoryListResponseDto search(
      UUID clientId,
      ReportSendStatus status,
      ReportTriggerType triggerType,
      ReportOverallStatus reportStatus,
      LocalDateTime from,
      LocalDateTime to,
      int page,
      int size) {
    int safePage = Math.max(0, page);
    int safeSize = size <= 0 ? 20 : Math.min(size, 200);
    Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "sentAt"));
    Page<WeeklyReportHistory> result = historyRepository.search(
        clientId, status, triggerType, reportStatus, from, to, pageable);

    List<WeeklyReportHistoryDto> items = result.getContent().stream()
        .map(WeeklyReportHistoryDto::from)
        .toList();

    return WeeklyReportHistoryListResponseDto.builder()
        .items(items)
        .page(result.getNumber())
        .size(result.getSize())
        .totalElements(result.getTotalElements())
        .totalPages(result.getTotalPages())
        .build();
  }

  @Transactional(readOnly = true)
  public WeeklyReportHistoryDetailDto findDetail(UUID historyId) {
    WeeklyReportHistory entity = historyRepository.findById(historyId).orElse(null);
    if (entity == null) {
      return null;
    }
    List<WeeklyReportHistoryRecipientDto> recipients = recipientRepository.findByHistoryId(historyId)
        .stream()
        .map(WeeklyReportHistoryRecipientDto::from)
        .toList();
    return WeeklyReportHistoryDetailDto.builder()
        .history(WeeklyReportHistoryDto.from(entity))
        .recipients(recipients)
        .build();
  }
}
