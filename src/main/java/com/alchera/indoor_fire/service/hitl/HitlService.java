package com.alchera.indoor_fire.service.hitl;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.entity.Hitl;
import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.database.entity.HitlUser;
import com.alchera.indoor_fire.database.repository.HitlRepository;
import com.alchera.indoor_fire.database.types.HitlStatus;
import com.alchera.indoor_fire.database.types.HitlType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class HitlService {
  private final HitlRepository hitlRepository;

  public HitlService(HitlRepository hitlRepository) {
    this.hitlRepository = hitlRepository;
  }

  @Transactional
  public Hitl saveHitl(InferenceLog inferenceLog, Camera camera, String imagePath) throws FireScoutError {
    try {
      Hitl hitl = new Hitl();
      hitl.setDetectImagePath(imagePath);
      hitl.setCamera(camera);

      // detectedAt 은 event.eventTime 과 동일하게 UTC 저장값으로 맞춘다. 시스템 기본 TZ 에 의존하면
      // 주간 리포트의 KST→UTC 집계 경계(KstTime)와 어긋나 카운트가 밀린다. (FSIF-1467)
      Long captureStartTimestamp = inferenceLog.getCaptureStartTimestamp();
      LocalDateTime captureStartDateTime = LocalDateTime.ofInstant(
          Instant.ofEpochMilli(captureStartTimestamp != null ? captureStartTimestamp : 0),
          ZoneOffset.UTC);
      hitl.setDetectedAt(captureStartDateTime);
      hitl.setStatus(HitlStatus.PENDING);

      Hitl savedHitl = hitlRepository.save(hitl);
      log.info("HITL record created successfully with ID: {}", savedHitl.getId());
      return savedHitl;
    } catch (Exception e) {
      log.error("Failed to save HITL record for inference log ID: {}", inferenceLog.getId(), e);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
  }

  @Transactional
  public Hitl saveHitlForDemo(Camera camera, String imagePath) throws FireScoutError {
    try {
      Hitl hitl = new Hitl();
      hitl.setDetectImagePath(imagePath);
      hitl.setCamera(camera);
      hitl.setDetectedAt(LocalDateTime.now());
      hitl.setStatus(HitlStatus.PENDING);
      hitl.setType(HitlType.DEMO_MODE);

      Hitl savedHitl = hitlRepository.save(hitl);
      log.info("HITL record created for demo mode with ID: {}", savedHitl.getId());
      return savedHitl;
    } catch (Exception e) {
      log.error("Failed to save HITL record for demo mode", e);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
  }

  public Hitl getHitlById(UUID id) throws FireScoutError {
    return hitlRepository.findById(id)
        .orElseThrow(() -> new FireScoutError(BaseResponseEnumCode.CODE_07));
  }

  public List<Hitl> getHitlsByStatus(HitlStatus status) {
    return hitlRepository.findByStatus(status);
  }

  public Page<Hitl> getHitlsByStatus(HitlStatus status, Pageable pageable) {
    return hitlRepository.findByStatus(status, pageable);
  }

  public List<Hitl> getHitlsByCamera(Camera camera) {
    return hitlRepository.findByCamera(camera);
  }

  public Page<Hitl> getHitlsByClientId(UUID clientId, Pageable pageable) {
    return hitlRepository.findByClientId(clientId, pageable);
  }

  public Page<Hitl> getHitlsByClientIdAndStatus(UUID clientId, HitlStatus status, Pageable pageable) {
    return hitlRepository.findByClientIdAndStatus(clientId, status, pageable);
  }

  @Transactional
  public Hitl updateHitlStatus(UUID hitlId, HitlStatus newStatus, HitlUser handler) throws FireScoutError {
    Hitl hitl = getHitlById(hitlId);
    hitl.setStatus(newStatus);
    hitl.setHandler(handler);
    hitl.setProcessedAt(LocalDateTime.now());

    Hitl updatedHitl = hitlRepository.save(hitl);
    log.info("HITL status updated to {} for ID: {} by handler: {}", newStatus, hitlId,
        handler != null ? handler.getId() : "system");
    return updatedHitl;
  }

  @Transactional
  public Hitl confirmDetection(UUID hitlId, HitlUser handler) throws FireScoutError {
    return updateHitlStatus(hitlId, HitlStatus.CONFIRMED, handler);
  }

  @Transactional
  public Hitl markAsFalseAlarm(UUID hitlId, HitlUser handler) throws FireScoutError {
    return updateHitlStatus(hitlId, HitlStatus.FALSE_ALARMS, handler);
  }

  public List<Hitl> getUnprocessedPendingItems() {
    return hitlRepository.findUnprocessedPendingItems();
  }

  public Long countByStatus(HitlStatus status) {
    return hitlRepository.countByStatus(status);
  }

  public Long countByClientIdAndStatus(UUID clientId, HitlStatus status) {
    return hitlRepository.countByClientIdAndStatus(clientId, status);
  }

  public List<Hitl> getHitlsByEvent(Event event) {
    return hitlRepository.findByEvent(event);
  }

  // yolo+clip 통과로 기록된 hitl 이 event_threshold 까지 넘어 event 로 승격됐을 때 연결한다.
  // event 로 이어진 건은 CONFIRMED 로 표시해 미처리 PENDING 목록에 남지 않게 한다.
  @Transactional
  public Hitl linkEvent(Hitl hitl, Event event) {
    hitl.setEvent(event);
    hitl.setStatus(HitlStatus.CONFIRMED);
    hitl.setProcessedAt(LocalDateTime.now());
    return hitlRepository.save(hitl);
  }
}