package com.alchera.indoor_fire.service.threshold;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport.CameraDelta;

@DisplayName("Auto Threshold 데일리 리포트(FSIF-1496) — 집계/메시지")
class AutoThresholdDailyReportNotifierTest {

  private final LocalDate date = LocalDate.of(2026, 7, 20);
  private final UUID clientA = UUID.randomUUID();
  private final UUID clientB = UUID.randomUUID();
  private final Map<UUID, String> names = Map.of(clientA, "고객사A", clientB, "고객사B");

  private AutoThresholdHistory row(UUID clientId, UUID cameraId, String cameraName,
                                   double before, double after, boolean reachedMax) {
    AutoThresholdHistory h = new AutoThresholdHistory();
    h.setClientId(clientId);
    h.setCameraId(cameraId);
    h.setCameraName(cameraName);
    h.setBeforeThreshold(before);
    h.setAfterThreshold(after);
    h.setReachedMax(reachedMax);
    h.setChangeSource(ThresholdChangeSource.AUTO);
    h.setAdjustedAt(LocalDateTime.of(2026, 7, 20, 1, 0));
    return h;
  }

  @Nested
  @DisplayName("from() 집계")
  class From {

    @Test
    @DisplayName("카메라별 start=최저 before, end=최고 after, delta·steps 계산")
    void cameraDelta() {
      UUID cam = UUID.randomUUID();
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(
          row(clientA, cam, "CAM1", 0.37, 0.47, false),
          row(clientA, cam, "CAM1", 0.47, 0.57, false)), names);

      assertThat(r.camerasUp()).isEqualTo(1);
      assertThat(r.steps()).isEqualTo(2);
      CameraDelta d = r.topClimbers().get(0);
      assertThat(d.startThreshold()).isEqualTo(0.37);
      assertThat(d.endThreshold()).isEqualTo(0.57);
      assertThat(d.delta()).isCloseTo(0.20, org.assertj.core.data.Offset.offset(1e-9));
      assertThat(d.steps()).isEqualTo(2);
      assertThat(d.clientName()).isEqualTo("고객사A");
    }

    @Test
    @DisplayName("정렬: 상승폭 desc, 동률이면 상승횟수 desc")
    void sorted() {
      UUID c1 = UUID.randomUUID();
      UUID c2 = UUID.randomUUID();
      UUID c3 = UUID.randomUUID();
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(
          row(clientA, c1, "C1", 0.37, 0.47, false),                 // delta 0.1 / 1회
          row(clientA, c2, "C2", 0.37, 0.47, false),                 // C2 delta 0.3 / 3회
          row(clientA, c2, "C2", 0.47, 0.57, false),
          row(clientA, c2, "C2", 0.57, 0.67, false),
          row(clientA, c3, "C3", 0.37, 0.67, false)), names);        // delta 0.3 / 1회
      assertThat(r.topClimbers()).extracting(CameraDelta::cameraName)
          .containsExactly("C2", "C3", "C1");
    }

    @Test
    @DisplayName("nearMax: endThreshold 가 0.9 이상이면 포함(경계값 0.9 포함)")
    void nearMaxBoundary() {
      UUID c = UUID.randomUUID();
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(
          row(clientA, c, "C", 0.80, 0.90, false)), names);
      assertThat(r.nearMax()).extracting(CameraDelta::cameraName).containsExactly("C");
    }

    @Test
    @DisplayName("clientId 가 null 이면 (미상 고객사) 버킷으로 합산되고 clientsAffected·byClient 가 정합")
    void nullClient() {
      UUID c = UUID.randomUUID();
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(
          row(null, c, "C", 0.37, 0.47, false)), names);
      assertThat(r.clientsAffected()).isEqualTo(1);
      assertThat(r.byClient()).hasSize(1);
      assertThat(r.byClient().get(0).clientName()).isEqualTo("(미상 고객사)");
    }

    @Test
    @DisplayName("빈 입력이면 isEmpty()=true")
    void empty() {
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(), names);
      assertThat(r.isEmpty()).isTrue();
      assertThat(r.camerasUp()).isZero();
    }

    @Test
    @DisplayName("MAX_LISTED_CAMERAS 초과 시 상한까지만 담고 omittedCameras 로 초과분 노출")
    void cap() {
      int total = AutoThresholdDailyReport.MAX_LISTED_CAMERAS + 5;
      List<AutoThresholdHistory> rows = new ArrayList<>();
      for (int i = 0; i < total; i++) {
        rows.add(row(clientA, UUID.randomUUID(), "C" + i, 0.37, 0.47, false));
      }
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, rows, names);
      assertThat(r.camerasUp()).isEqualTo(total);
      assertThat(r.topClimbers()).hasSize(AutoThresholdDailyReport.MAX_LISTED_CAMERAS);
      assertThat(r.omittedCameras()).isEqualTo(5);
    }

    @Test
    @DisplayName("maxListed=Integer.MAX_VALUE 면 전체를 담고 omittedCameras=0 (preview 경로)")
    void unlimited() {
      int total = AutoThresholdDailyReport.MAX_LISTED_CAMERAS + 5;
      List<AutoThresholdHistory> rows = new ArrayList<>();
      for (int i = 0; i < total; i++) {
        rows.add(row(clientA, UUID.randomUUID(), "C" + i, 0.37, 0.47, false));
      }
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, rows, names, Integer.MAX_VALUE);
      assertThat(r.topClimbers()).hasSize(total);
      assertThat(r.omittedCameras()).isZero();
    }

    @Test
    @DisplayName("nearMax 도 maxListed 로 상한, nearMaxTotal·omittedNearMax 로 초과분 노출")
    void nearMaxCap() {
      List<AutoThresholdHistory> rows = new ArrayList<>();
      for (int i = 0; i < 4; i++) {
        rows.add(row(clientA, UUID.randomUUID(), "N" + i, 0.85, 0.95, false)); // 모두 ≥0.9
      }
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, rows, names, 2);
      assertThat(r.nearMax()).hasSize(2);
      assertThat(r.nearMaxTotal()).isEqualTo(4);
      assertThat(r.omittedNearMax()).isEqualTo(2);
    }
  }

  @Nested
  @DisplayName("buildMessage()")
  class Message {

    private AutoThresholdDailyReport oneCamera() {
      return AutoThresholdDailyReport.from(date, List.of(
          row(clientA, UUID.randomUUID(), "C", 0.37, 0.47, false)), names);
    }

    @Test
    @DisplayName("타이틀에 환경 라벨이 붙는다")
    void envLabel() {
      assertThat(AutoThresholdDailyReportNotifier.buildMessage(oneCamera(), "PROD"))
          .contains("데일리 요약 리포트 [PROD]");
    }

    @Test
    @DisplayName("빈 리포트는 개요만, 목록 섹션 없음")
    void emptyMessage() {
      AutoThresholdDailyReport r = AutoThresholdDailyReport.from(date, List.of(), names);
      String msg = AutoThresholdDailyReportNotifier.buildMessage(r, "QA");
      assertThat(msg).contains("상승 카메라: 0대");
      assertThat(msg).doesNotContain("상승 고객사 및 카메라 목록");
    }

    @Test
    @DisplayName("nearMax 가 없으면 상한 근접 섹션이 생략된다")
    void noNearMaxSection() {
      assertThat(AutoThresholdDailyReportNotifier.buildMessage(oneCamera(), "PROD"))
          .doesNotContain("상한 근접");
    }
  }
}
