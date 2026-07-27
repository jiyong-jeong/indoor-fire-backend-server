package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.entity.Hitl;
import com.alchera.indoor_fire.database.entity.HitlUser;
import com.alchera.indoor_fire.database.types.HitlStatus;

@Repository
public interface HitlRepository extends JpaRepository<Hitl, UUID> {

  List<Hitl> findByStatus(HitlStatus status);

  List<Hitl> findByCamera(Camera camera);

  List<Hitl> findByHandler(HitlUser handler);

  Page<Hitl> findByStatus(HitlStatus status, Pageable pageable);

  Page<Hitl> findByCamera(Camera camera, Pageable pageable);

  Page<Hitl> findByHandler(HitlUser handler, Pageable pageable);

  List<Hitl> findByCameraAndStatus(Camera camera, HitlStatus status);

  List<Hitl> findByDetectedAtBetween(LocalDateTime startDate, LocalDateTime endDate);

  @Query("SELECT h FROM Hitl h WHERE h.camera.id = :cameraId AND h.status = :status ORDER BY h.detectedAt DESC")
  List<Hitl> findByCameraIdAndStatusOrderByDetectedAtDesc(@Param("cameraId") UUID cameraId, @Param("status") HitlStatus status);

  @Query("SELECT h FROM Hitl h WHERE h.camera.device.client.id = :clientId ORDER BY h.detectedAt DESC")
  Page<Hitl> findByClientId(@Param("clientId") UUID clientId, Pageable pageable);

  @Query("SELECT h FROM Hitl h WHERE h.camera.device.client.id = :clientId AND h.status = :status ORDER BY h.detectedAt DESC")
  Page<Hitl> findByClientIdAndStatus(@Param("clientId") UUID clientId, @Param("status") HitlStatus status, Pageable pageable);

  @Query("SELECT COUNT(h) FROM Hitl h WHERE h.status = :status")
  Long countByStatus(@Param("status") HitlStatus status);

  @Query("SELECT COUNT(h) FROM Hitl h WHERE h.camera.device.client.id = :clientId AND h.status = :status")
  Long countByClientIdAndStatus(@Param("clientId") UUID clientId, @Param("status") HitlStatus status);

  // 주간 리포트 'AI 자동 탐지 / 이번 주 탐지' — 기간 내 client 단위 yolo+clip 통과분 전량. (FSIF-1467)
  // hitl 은 yolo+clip 통과 기록용으로 쓰이므로 status(리뷰 결과)와 무관하게 센다. 데모/삭제분은 제외해
  // 카메라별 목록·event 집계와 기준을 맞춘다. inference_log 직접 집계는 부하가 커 hitl 로 대체한다.
  @Query("SELECT COUNT(h) FROM Hitl h WHERE h.camera.device.client.id = :clientId AND h.camera.isDeleted = false AND h.camera.device.isDeleted = false AND h.type <> 'DEMO_MODE' AND h.detectedAt BETWEEN :start AND :end")
  long countByClientIdAndDetectedAtBetween(@Param("clientId") UUID clientId,
      @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

  // 주간 리포트 '이번 주 탐지' — 기간 내 client 단위 HITL 발생 건수 (status 로 화재 확정 건만 집계, FSIF-1448)
  // 삭제된 카메라/장비의 탐지는 제외해 카메라별 목록(findAllByClientForReport)과 집계 기준을 맞춘다. (FSIF-1448)
  @Query("SELECT COUNT(h) FROM Hitl h WHERE h.camera.device.client.id = :clientId AND h.camera.isDeleted = false AND h.camera.device.isDeleted = false AND h.status = :status AND h.detectedAt BETWEEN :start AND :end")
  long countByClientIdAndStatusAndDetectedAtBetween(@Param("clientId") UUID clientId,
      @Param("status") HitlStatus status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

  // 카메라별 기간 내 HITL 발생 건수 (status 로 화재 확정 건만 집계, FSIF-1448)
  @Query("SELECT COUNT(h) FROM Hitl h WHERE h.camera.id = :cameraId AND h.status = :status AND h.detectedAt BETWEEN :start AND :end")
  int countByCameraIdAndStatusAndDetectedAtBetween(@Param("cameraId") UUID cameraId,
      @Param("status") HitlStatus status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

  // 카메라별 기간 내 첫 HITL (최초 탐지 시각용, status 필터 적용 — FSIF-1448)
  @Query("SELECT h FROM Hitl h WHERE h.camera.id = :cameraId AND h.status = :status AND h.detectedAt BETWEEN :start AND :end ORDER BY h.detectedAt ASC")
  List<Hitl> findFirstByCameraIdAndStatusAndDetectedAtBetween(@Param("cameraId") UUID cameraId,
      @Param("status") HitlStatus status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

  // 카메라별 기간 내 대표 이미지용 HITL (detectImagePath 보유, 최신순, status 필터 적용 — FSIF-1448)
  @Query("SELECT h FROM Hitl h WHERE h.camera.id = :cameraId AND h.status = :status AND h.detectedAt BETWEEN :start AND :end AND h.detectImagePath IS NOT NULL ORDER BY h.detectedAt DESC")
  List<Hitl> findRepresentativeImageHitl(@Param("cameraId") UUID cameraId,
      @Param("status") HitlStatus status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

  @Query("SELECT h FROM Hitl h WHERE h.processedAt IS NULL AND h.status = 'PENDING' ORDER BY h.detectedAt ASC")
  List<Hitl> findUnprocessedPendingItems();

  List<Hitl> findByEvent(Event event);
}