package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;

@Repository
public interface AutoThresholdHistoryRepository extends JpaRepository<AutoThresholdHistory, UUID> {

  /**
   * 일일 상승 요약용: 기간(adjustedAt 은 UTC 저장) 내 <b>AUTO(자동 조정)</b>로 '상승'(after &gt; before)한
   * 이력만 조회한다. MANUAL(관리자 수동 변경)은 제외 — 리포트 목적이 '자동 상승' 현황 파악이기 때문.
   * from(포함) ~ to(미포함). 카메라별 집계는 애플리케이션에서 수행한다.
   */
  @Query("SELECT h FROM AutoThresholdHistory h " +
      "WHERE h.adjustedAt >= :from AND h.adjustedAt < :to " +
      "AND h.changeSource = com.alchera.indoor_fire.database.types.ThresholdChangeSource.AUTO " +
      "AND h.afterThreshold > h.beforeThreshold " +
      "ORDER BY h.adjustedAt")
  List<AutoThresholdHistory> findIncreasesBetween(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to);

  Page<AutoThresholdHistory> findByCameraIdOrderByAdjustedAtDesc(UUID cameraId, Pageable pageable);

  Page<AutoThresholdHistory> findByClientIdOrderByAdjustedAtDesc(UUID clientId, Pageable pageable);

  @Query("SELECT h FROM AutoThresholdHistory h " +
      "WHERE (:clientId IS NULL OR h.clientId = :clientId) " +
      "AND (:cameraId IS NULL OR h.cameraId = :cameraId) " +
      "AND (:changeSource IS NULL OR h.changeSource = :changeSource) " +
      "AND (CAST(:from AS timestamp) IS NULL OR h.adjustedAt >= :from) " +
      "AND (CAST(:to AS timestamp) IS NULL OR h.adjustedAt <= :to) " +
      "ORDER BY h.adjustedAt DESC")
  Page<AutoThresholdHistory> search(
      @Param("clientId") UUID clientId,
      @Param("cameraId") UUID cameraId,
      @Param("changeSource") ThresholdChangeSource changeSource,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);
}
