package com.alchera.indoor_fire.dto.threshold;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;

/**
 * Auto Threshold 일일 상승 요약(FSIF-1478 후속). 특정 KST 날짜에 event_threshold 가
 * AUTO(자동)로 상승한 카메라들을 집계한 결과 모델. 집계 로직은 순수 함수({@link #from})로 두어
 * 테스트를 용이하게 한다.
 *
 * <p>모든 지표(camerasUp/steps/clientsAffected/byClient)는 <b>cameraId 가 있는 행</b>만을
 * 동일하게 대상으로 삼아 서로 정합한다. clientId 가 없는 행은 "(미상 고객사)" 버킷으로 합산한다.
 *
 * <p>목록(topClimbers/nearMax)은 {@code maxListed} 로 상한을 둔다. Slack 발송은 100 으로 잘라
 * 메시지 폭주/유실을 막고, preview 경로는 {@code Integer.MAX_VALUE} 로 전체를 담는다.
 */
public record AutoThresholdDailyReport(
    LocalDate date,
    int camerasUp,
    int steps,
    int clientsAffected,
    List<CameraDelta> topClimbers,
    List<CameraDelta> nearMax,
    int nearMaxTotal,
    List<ClientCount> byClient) {

  /** 상한 근접 경고 기준(이 값 이상이면 실화재 감지 여력이 크게 줄어든 것으로 본다). */
  public static final double NEAR_MAX_THRESHOLD = 0.9;
  /** Slack 발송 시 카메라 목록 최대 표시 수. 초과 시 Notifier 가 "…외 N대"로 안내. */
  public static final int MAX_LISTED_CAMERAS = 100;
  private static final UUID NIL = new UUID(0L, 0L);

  /** 카메라 단위 상승 요약. startThreshold=기간 내 최저 before, endThreshold=기간 내 최고 after. */
  public record CameraDelta(String clientName, String cameraName, UUID cameraId,
                            int steps, double startThreshold, double endThreshold,
                            double delta, boolean reachedMax) {}

  /** 고객사 단위 상승 카메라/스텝 수. */
  public record ClientCount(String clientName, int cameras, int steps) {}

  public boolean isEmpty() {
    return camerasUp == 0;
  }

  /** camerasUp 이 표시된 topClimbers 수보다 많으면(=상한으로 잘림) 생략된 카메라 수. */
  public int omittedCameras() {
    return Math.max(0, camerasUp - topClimbers.size());
  }

  /** 상한 근접 카메라가 상한으로 잘렸을 때 생략된 수. */
  public int omittedNearMax() {
    return Math.max(0, nearMaxTotal - nearMax.size());
  }

  /** Slack 발송 기본 상한(100)으로 집계. */
  public static AutoThresholdDailyReport from(LocalDate date, List<AutoThresholdHistory> allRows,
                                              Map<UUID, String> clientNameById) {
    return from(date, allRows, clientNameById, MAX_LISTED_CAMERAS);
  }

  /**
   * 순수 함수 — 상승 이력 rows(AUTO, after &gt; before 만 넘어온다고 가정)와 고객사명 맵으로 요약을 만든다.
   * 리포트는 카메라 단위이므로 cameraId 가 있는 행만 대상으로 모든 지표를 일관되게 집계한다.
   *
   * @param date            요약 대상 KST 날짜
   * @param allRows         해당 기간 AUTO 상승 이력
   * @param clientNameById  clientId → 표시용 고객사명
   * @param maxListed       목록(상승/상한근접) 최대 표시 수. 초과분은 omittedCameras/omittedNearMax 로 노출
   */
  public static AutoThresholdDailyReport from(LocalDate date, List<AutoThresholdHistory> allRows,
                                              Map<UUID, String> clientNameById, int maxListed) {
    List<AutoThresholdHistory> rows = allRows.stream()
        .filter(h -> h.getCameraId() != null)
        .toList();

    // 카메라별 그룹핑 → CameraDelta
    Map<UUID, List<AutoThresholdHistory>> byCamera = rows.stream()
        .collect(Collectors.groupingBy(AutoThresholdHistory::getCameraId, LinkedHashMap::new, Collectors.toList()));

    List<CameraDelta> deltas = new ArrayList<>();
    for (Map.Entry<UUID, List<AutoThresholdHistory>> e : byCamera.entrySet()) {
      List<AutoThresholdHistory> hs = e.getValue();
      double start = hs.stream().map(AutoThresholdHistory::getBeforeThreshold)
          .filter(Objects::nonNull).mapToDouble(Double::doubleValue).min().orElse(0.0);
      double end = hs.stream().map(AutoThresholdHistory::getAfterThreshold)
          .filter(Objects::nonNull).mapToDouble(Double::doubleValue).max().orElse(0.0);
      boolean reachedMax = hs.stream().anyMatch(h -> Boolean.TRUE.equals(h.getReachedMax()));
      AutoThresholdHistory any = hs.get(0);
      String clientName = nameOf(clientNameById, any.getClientId());
      deltas.add(new CameraDelta(clientName, any.getCameraName(), e.getKey(),
          hs.size(), start, end, end - start, reachedMax));
    }
    // 상승폭 desc, 동률이면 상승횟수 desc
    deltas.sort(Comparator.comparingDouble(CameraDelta::delta).reversed()
        .thenComparing(Comparator.comparingInt(CameraDelta::steps).reversed()));

    List<CameraDelta> topClimbers = deltas.stream().limit(maxListed).toList();

    List<CameraDelta> nearMaxAll = deltas.stream()
        .filter(d -> d.endThreshold() >= NEAR_MAX_THRESHOLD)
        .sorted(Comparator.comparingDouble(CameraDelta::endThreshold).reversed())
        .toList();
    List<CameraDelta> nearMax = nearMaxAll.stream().limit(maxListed).toList();

    // 고객사별 그룹핑 (null clientId 는 "(미상 고객사)" 버킷). clientsAffected 도 동일 버킷 기준.
    Map<UUID, List<AutoThresholdHistory>> byClientRows = rows.stream()
        .collect(Collectors.groupingBy(h -> h.getClientId() == null ? NIL : h.getClientId(),
            LinkedHashMap::new, Collectors.toList()));

    List<ClientCount> byClient = byClientRows.entrySet().stream()
        .map(en -> new ClientCount(
            nameOf(clientNameById, en.getKey()),
            (int) en.getValue().stream().map(AutoThresholdHistory::getCameraId).distinct().count(),
            en.getValue().size()))
        .sorted(Comparator.comparingInt(ClientCount::cameras).reversed()
            .thenComparing(Comparator.comparingInt(ClientCount::steps).reversed()))
        .toList();

    return new AutoThresholdDailyReport(date, byCamera.size(), rows.size(), byClientRows.size(),
        topClimbers, nearMax, nearMaxAll.size(), byClient);
  }

  private static String nameOf(Map<UUID, String> names, UUID clientId) {
    if (clientId == null) {
      return "(미상 고객사)";
    }
    return names.getOrDefault(clientId, "(미상 고객사)");
  }
}
