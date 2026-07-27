package com.alchera.indoor_fire.service.threshold;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.AutoThresholdHistoryRepository;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdHistoryDto;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdHistoryListResponseDto;
import com.alchera.indoor_fire.service.slack.SlackService;
import com.alchera.indoor_fire.util.time.KstTime;

import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 적용/변경 이력 기록·조회 서비스 (FSIF-1478).
 *
 * - 자동 조정(AUTO)·수동 변경(MANUAL) 모두를 기록한다. 실제 값 변화가 없어도(상한 clamp) 이력을 남긴다.
 * - AUTO 조정으로 값이 상한(1.0)에 '도달(상승)'한 순간에만 monitoring Slack 알람을 울린다.
 * - 이력 기록 실패가 threshold 변경(호출측) 흐름을 막지 않도록 별도 트랜잭션(REQUIRES_NEW)에서
 *   저장하고 실패를 격리한다. 메서드 레벨 {@code @Transactional(REQUIRES_NEW)} 는 저장 실패로
 *   해당 트랜잭션이 rollback-only 로 마킹되면 커밋 시점에 {@code UnexpectedRollbackException} 이
 *   호출측으로 던져져 격리가 깨지므로, {@link TransactionTemplate} 로 저장만 독립 경계에 넣는다.
 */
@Service
@Slf4j
public class AutoThresholdHistoryService {

  static final double MAX_THRESHOLD = 1.0;
  private static final double EPSILON = 1e-9;
  private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private final AutoThresholdHistoryRepository historyRepository;
  private final SlackService slackService;
  private final TransactionTemplate recordTxTemplate;

  public AutoThresholdHistoryService(
      AutoThresholdHistoryRepository historyRepository,
      SlackService slackService,
      PlatformTransactionManager transactionManager) {
    this.historyRepository = historyRepository;
    this.slackService = slackService;
    this.recordTxTemplate = new TransactionTemplate(transactionManager);
    this.recordTxTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  /**
   * threshold 변경 이력을 기록한다. camera 로부터 device/client id(nullable)와 이름 스냅샷을 추출한다.
   * 저장은 독립 트랜잭션에서 수행하며, 실패해도 예외를 전파하지 않고 null 을 반환한다.
   */
  public AutoThresholdHistory record(Camera camera, Double before, Double after, ThresholdChangeSource source) {
    if (camera == null || after == null || source == null) {
      log.warn("Skip auto-threshold history: camera/after/source must not be null (source={})", source);
      return null;
    }

    Device device = camera.getDevice();
    UUID deviceId = device != null ? device.getId() : null;
    Client client = device != null ? device.getClient() : null;
    UUID clientId = client != null ? client.getId() : null;

    boolean atMax = after >= MAX_THRESHOLD - EPSILON;
    boolean roseToMax = atMax && (before == null || after > before + EPSILON);

    AutoThresholdHistory history = new AutoThresholdHistory();
    history.setCameraId(camera.getId());
    history.setDeviceId(deviceId);
    history.setClientId(clientId);
    history.setCameraName(camera.getName());
    history.setBeforeThreshold(before);
    history.setAfterThreshold(after);
    history.setChangeSource(source);
    history.setReachedMax(atMax);
    history.setAdjustedAt(LocalDateTime.now());

    AutoThresholdHistory saved;
    try {
      // 저장만 독립 트랜잭션에 넣어, 실패 시 이 경계 안에서 rollback 되고 호출측 트랜잭션에는
      // rollback-only 마킹이 번지지 않게 한다.
      saved = recordTxTemplate.execute(status -> historyRepository.save(history));
    } catch (Exception e) {
      log.error("Failed to persist auto-threshold history: cameraId={}, source={}, before={}, after={}, err={}",
          camera.getId(), source, before, after, e.getMessage(), e);
      return null;
    }

    if (source == ThresholdChangeSource.AUTO && roseToMax) {
      notifyReachedMax(camera, clientId, before, after);
    }
    return saved;
  }

  private void notifyReachedMax(Camera camera, UUID clientId, Double before, Double after) {
    try {
      String message = String.format(
          "⚠️ *Auto Threshold 상한 도달*%n"
              + "카메라: %s (ID: %s)%n"
              + "고객사 ID: %s%n"
              + "threshold: %s → %s (상한 %.2f)%n"
              + "시각: %s (KST)",
          camera.getName(), camera.getId(),
          clientId != null ? clientId : "N/A",
          before != null ? before : "N/A", after, MAX_THRESHOLD,
          KstTime.formatKst(LocalDateTime.now(), TS_FORMAT));
      slackService.sendMonitoringMessage(message);
    } catch (Exception e) {
      // 알람 실패는 이력 기록/threshold 변경을 방해하지 않는다.
      log.error("Failed to send auto-threshold max Slack alert for camera {}: {}",
          camera.getId(), e.getMessage(), e);
    }
  }

  @Transactional(readOnly = true)
  public AutoThresholdHistoryListResponseDto search(
      UUID clientId,
      UUID cameraId,
      ThresholdChangeSource changeSource,
      LocalDateTime from,
      LocalDateTime to,
      int page,
      int size) {
    int safePage = Math.max(0, page);
    int safeSize = size <= 0 ? 20 : Math.min(size, 200);
    Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "adjustedAt"));
    Page<AutoThresholdHistory> result =
        historyRepository.search(clientId, cameraId, changeSource, from, to, pageable);

    List<AutoThresholdHistoryDto> items = result.getContent().stream()
        .map(AutoThresholdHistoryDto::from)
        .toList();

    return AutoThresholdHistoryListResponseDto.builder()
        .items(items)
        .page(result.getNumber())
        .size(result.getSize())
        .totalElements(result.getTotalElements())
        .totalPages(result.getTotalPages())
        .build();
  }
}
