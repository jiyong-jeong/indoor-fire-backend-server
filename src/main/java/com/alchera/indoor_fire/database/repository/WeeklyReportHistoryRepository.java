package com.alchera.indoor_fire.database.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.WeeklyReportHistory;
import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;

@Repository
public interface WeeklyReportHistoryRepository extends JpaRepository<WeeklyReportHistory, UUID> {

  Page<WeeklyReportHistory> findByClientIdOrderBySentAtDesc(UUID clientId, Pageable pageable);

  List<WeeklyReportHistory> findByClientIdAndPeriodStartAndPeriodEnd(
      UUID clientId, LocalDate periodStart, LocalDate periodEnd);

  Page<WeeklyReportHistory> findByStatusOrderBySentAtDesc(ReportSendStatus status, Pageable pageable);

  @Query("SELECT h FROM WeeklyReportHistory h " +
      "WHERE h.sentAt BETWEEN :from AND :to " +
      "ORDER BY h.sentAt DESC")
  Page<WeeklyReportHistory> findBySentAtBetween(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);

  @Query("SELECT h FROM WeeklyReportHistory h " +
      "WHERE (:clientId IS NULL OR h.clientId = :clientId) " +
      "AND (:status IS NULL OR h.status = :status) " +
      "AND (:triggerType IS NULL OR h.triggerType = :triggerType) " +
      "AND (:reportStatus IS NULL OR h.reportStatus = :reportStatus) " +
      "AND (CAST(:from AS timestamp) IS NULL OR h.sentAt >= :from) " +
      "AND (CAST(:to AS timestamp) IS NULL OR h.sentAt <= :to) " +
      "ORDER BY h.sentAt DESC")
  Page<WeeklyReportHistory> search(
      @Param("clientId") UUID clientId,
      @Param("status") ReportSendStatus status,
      @Param("triggerType") ReportTriggerType triggerType,
      @Param("reportStatus") ReportOverallStatus reportStatus,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);
}
