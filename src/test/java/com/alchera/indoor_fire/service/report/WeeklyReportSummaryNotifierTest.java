package com.alchera.indoor_fire.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.service.report.WeeklyReportDispatchOutcome.Category;

@DisplayName("주간 리포트 발송 결과 노티(FSIF-1437) — 분류 및 메시지 구성")
class WeeklyReportSummaryNotifierTest {

  private final LocalDate start = LocalDate.of(2026, 6, 26);
  private final LocalDate end = LocalDate.of(2026, 7, 2);

  private Client client(String name, boolean demo) {
    Client c = new Client(name, name + "-현장");
    c.setIsDemoMode(demo);
    return c;
  }

  private Device device(String name, String job) {
    Device d = new Device();
    d.setName(name);
    d.setPrometheusJob(job);
    return d;
  }

  private WeeklyReportSendResult result(ReportSendStatus status, String error) {
    return WeeklyReportSendResult.builder().status(status).errorMessage(error).build();
  }

  private WeeklyReportDto reportWith(HwUnit... units) {
    return WeeklyReportDto.builder().hwUnits(List.of(units)).build();
  }

  private HwUnit hw(String job, Double cpu, Double mem, Double storage) {
    return HwUnit.builder().id(job).cpu(cpu).mem(mem).storage(storage).build();
  }

  @Nested
  @DisplayName("고객사 분류")
  class Classification {

    @Test
    @DisplayName("모든 device 의 리소스가 수집되면 발송 성공")
    void success() {
      Device d = device("dev-1", "job-1");
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("A사", false), List.of(d),
          reportWith(hw("job-1", 12.0, 30.0, 40.0)),
          result(ReportSendStatus.SUCCESS, null));

      assertThat(o.getCategory()).isEqualTo(Category.SUCCESS);
    }

    @Test
    @DisplayName("리소스를 하나도 수집하지 못한 device 가 있으면 발송됨·데이터 미수집(발송 실패 아님)")
    void sentDataIncomplete() {
      Device d1 = device("dev-1", "job-1");
      Device d2 = device("dev-2", "job-2");
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("B사", false), List.of(d1, d2),
          reportWith(hw("job-1", 12.0, 30.0, 40.0), hw("job-2", null, null, null)),
          result(ReportSendStatus.SUCCESS, null));

      assertThat(o.getCategory()).isEqualTo(Category.SENT_DATA_INCOMPLETE);
      assertThat(o.getReason()).isEqualTo("데이터 미수집");
      assertThat(o.getUndetectedDevices()).containsExactly("dev-2");
    }

    @Test
    @DisplayName("이메일 발송 실패는 송신 실패로 분류하고 사유를 한글로 매핑")
    void sendFailure() {
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("C사", false), List.of(),
          reportWith(), result(ReportSendStatus.FAILED, "SMTP timeout"));

      assertThat(o.getCategory()).isEqualTo(Category.SEND_FAILURE);
      // 원문 SMTP 메시지가 아니라 한글 사유가 노출된다(원문은 히스토리/로그에만 보존).
      assertThat(o.getReason()).isEqualTo("연결·타임아웃");
    }

    @Test
    @DisplayName("삭제된 device 의 job 이 리포트 hwUnits 에 null 지표로 남아도 미수집 목록에 raw job ID 로 노출되지 않는다")
    void excludesDeletedJobFromUndetected() {
      Device live = device("dev-live", "job-live");
      Device renamed = device("AdminAccount_86634_deleted_2025-06-02T05:21:03.4", "job-deleted");

      // 리포트 hwUnits 에는 삭제된 device 의 job 이 여전히 null 지표로 남아 있는 상황
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("Administrator", false), List.of(live, renamed),
          reportWith(hw("job-live", 1.0, 2.0, 3.0), hw("job-deleted", null, null, null)),
          result(ReportSendStatus.SUCCESS, null));

      assertThat(o.getUndetectedDevices()).doesNotContain("job-deleted");
      assertThat(o.getCategory()).isEqualTo(Category.SUCCESS);
    }

    @Test
    @DisplayName("데모 모드 고객사도 리포트는 발송되므로 일반 고객사와 동일하게 발송 결과로 분류(미송신 아님)")
    void demoModeIsClassifiedByResult() {
      // 데모 모드 + 정상 발송(SUCCESS) → 발송 성공
      WeeklyReportDispatchOutcome success = WeeklyReportDispatchOutcome.classify(
          client("D사", true), List.of(device("dev-1", "job-1")),
          reportWith(hw("job-1", 12.0, 30.0, 40.0)),
          result(ReportSendStatus.SUCCESS, null));
      assertThat(success.getCategory()).isEqualTo(Category.SUCCESS);

      // 데모 모드라도 데이터를 하나도 수집하지 못하면 발송됨·데이터 미수집
      WeeklyReportDispatchOutcome dataIncomplete = WeeklyReportDispatchOutcome.classify(
          client("D사", true), List.of(device("dev-1", "job-1")),
          reportWith(hw("job-1", null, null, null)),
          result(ReportSendStatus.SUCCESS, null));
      assertThat(dataIncomplete.getCategory()).isEqualTo(Category.SENT_DATA_INCOMPLETE);
    }

    @Test
    @DisplayName("수신자가 없어 SKIP 된 고객사는 미송신 대상")
    void skippedIsNotSent() {
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("E사", false), List.of(),
          reportWith(), result(ReportSendStatus.SKIPPED, "No recipients configured"));

      assertThat(o.getCategory()).isEqualTo(Category.NOT_SENT);
      assertThat(o.getReason()).isEqualTo("수신자 없음");
    }

    @Test
    @DisplayName("prometheusJob 미설정 device 는 판정에서 제외되어 미수집 목록에 나타나지 않는다")
    void unassignedDeviceExcludedFromUndetected() {
      Device withJob = device("dev-1", "job-1");
      Device noJob = device("dev-2", null);
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("F사", false), List.of(withJob, noJob),
          reportWith(hw("job-1", 12.0, 30.0, 40.0)),
          result(ReportSendStatus.SUCCESS, null));

      assertThat(o.getCategory()).isEqualTo(Category.SUCCESS);
      assertThat(o.getUndetectedDevices()).isEmpty();
    }

    @Test
    @DisplayName("빈 문자열 prometheusJob device 는 '데이터 미수집' 목록에 나타나지 않는다 (FSIF-1460)")
    void blankJobExcludedFromUndetected() {
      Device withJob = device("dev-1", "job-1");
      Device blankJob = device("저사양기기하이드림", "");

      // getHwUnits 가 빈 문자열 job device 를 제외하므로 hwUnits 에는 job-1 만 남는다
      WeeklyReportDispatchOutcome o = WeeklyReportDispatchOutcome.classify(
          client("G사", false), List.of(withJob, blankJob),
          reportWith(hw("job-1", 12.0, 30.0, 40.0)),
          result(ReportSendStatus.SUCCESS, null));

      assertThat(o.getCategory()).isEqualTo(Category.SUCCESS);
      assertThat(o.getUndetectedDevices()).isEmpty();
    }
  }

  @Nested
  @DisplayName("메시지 구성")
  class Message {

    @Test
    @DisplayName("실패 0건이어도 요약(전체/성공/실패 카운트)을 항상 구성한다")
    void alwaysBuildsSummaryEvenWhenNoFailures() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("A사", false), List.of(device("dev-1", "job-1")),
          reportWith(hw("job-1", 12.0, 30.0, 40.0)),
          result(ReportSendStatus.SUCCESS, null)));

      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");

      assertThat(msg).contains("[주간 리포트 발송 결과] [PROD]");
      assertThat(msg).contains("2026-06-26 ~ 2026-07-02");
      assertThat(msg).contains("발송 성공: 1");
      assertThat(msg).contains("그 중 부분 데이터 미수집(device 지표만 비어있는 고객사): 0");
      assertThat(msg).contains("미발송: 0");
    }

    @Test
    @DisplayName("모드는 service.api.service.url 문자열로 추론한다")
    void resolvesEnvironmentFromUrl() {
      assertThat(WeeklyReportSummaryNotifier.resolveEnvironment("https://dev-api.example.com")).isEqualTo("DEV");
      assertThat(WeeklyReportSummaryNotifier.resolveEnvironment("https://qa-api.example.com")).isEqualTo("QA");
      assertThat(WeeklyReportSummaryNotifier.resolveEnvironment("http://localhost:8080")).isEqualTo("LOCAL");
      assertThat(WeeklyReportSummaryNotifier.resolveEnvironment("https://api.example.com")).isEqualTo("PROD");
      assertThat(WeeklyReportSummaryNotifier.resolveEnvironment(null)).isEqualTo("PROD");
    }

    @Test
    @DisplayName("발송 성공(부분 데이터 미수집)·미발송(발송 실패·수신자 없음) 섹션을 명단과 함께 표기한다")
    void listsAllSections() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("성공사", false), List.of(device("d1", "job-1")),
          reportWith(hw("job-1", 1.0, 2.0, 3.0)), result(ReportSendStatus.SUCCESS, null)));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("데이터없음사", false), List.of(device("죽은장비", "job-2")),
          reportWith(hw("job-2", null, null, null)), result(ReportSendStatus.SUCCESS, null)));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("발송실패사", false), List.of(), reportWith(),
          result(ReportSendStatus.FAILED, "SMTP timeout")));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("수신자없음사", false), List.of(), reportWith(),
          result(ReportSendStatus.SKIPPED, "No recipients configured")));

      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");

      // 이메일이 나간 성공사 + 부분 데이터 미수집사가 발송 성공으로 함께 집계된다(FSIF-1450)
      assertThat(msg).contains("발송 성공: 2");
      assertThat(msg).contains("그 중 부분 데이터 미수집(device 지표만 비어있는 고객사): 1");
      // 미발송 = 수신자 없음(1) + 발송 실패(1)
      assertThat(msg).contains("미발송: 2");
      assertThat(msg).contains("그 중 수신자 없음(수신자 0명): 1");
      assertThat(msg).contains("기타 오류로 인한 발송 실패(SMTP 실패): 1");
      assertThat(msg).contains("발송됨 · 부분 데이터 미수집 고객사");
      assertThat(msg).contains("데이터 미수집 디바이스: 죽은장비");
      assertThat(msg).contains("발송 실패 고객사 (이메일 발송 실패)");
      assertThat(msg).contains("연결·타임아웃");
      assertThat(msg).doesNotContain("SMTP timeout");   // 원문은 노티에 노출하지 않음
      assertThat(msg).contains("수신자 없음");
      // '송신' 용어는 '발송'으로 통일되어 더 이상 노출되지 않는다(담당자 답변 6).
      assertThat(msg).doesNotContain("송신");
      assertThat(msg).doesNotContain("미송신");
    }

    @Test
    @DisplayName("미발송 하위 4개 사유가 정해진 순서로 렌더되고 buildMessage·buildBlocks 가 동일 카운트로 집계한다 (순서 회귀 방지)")
    void subLinesKeepOrderAndBothRenderersAgree() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      // 발송 성공 2 (그 중 부분 데이터 미수집 1) / 미발송 4 (수신자 없음 1·데이터 미수집 1·판정 제외 1·발송 실패 1)
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("성공사", false), List.of(device("d1", "job-1")),
          reportWith(hw("job-1", 1.0, 2.0, 3.0)), result(ReportSendStatus.SUCCESS, null)));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("부분미수집사", false), List.of(device("죽은장비", "job-2")),
          reportWith(hw("job-2", null, null, null)), result(ReportSendStatus.SUCCESS, null)));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("수신자없음사", false), List.of(), reportWith(),
          result(ReportSendStatus.SKIPPED, "No recipients configured")));
      summary.add(WeeklyReportDispatchOutcome.skippedNoData(client("미수집사", false), List.of("죽은장비A")));
      summary.add(WeeklyReportDispatchOutcome.skippedUnassigned(client("판정제외사", false), List.of("미설정장비A")));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("발송실패사", false), List.of(), reportWith(),
          result(ReportSendStatus.FAILED, "SMTP timeout")));

      // buildMessage 개요 순서: 발송 성공 → 부분 데이터 미수집 → 미발송 → (수신자 없음 → 데이터 미수집 → 판정 제외 → 발송 실패)
      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");
      assertOrdered(msg,
          "• 발송 성공:",
          "부분 데이터 미수집(device 지표만 비어있는 고객사)",
          "• 미발송:",
          "수신자 없음(수신자 0명)",
          "데이터 미수집(job이 있으나 데이터 없음)",
          "판정 제외(prometheusJob 미설정)",
          "기타 오류로 인한 발송 실패(SMTP 실패)");

      // buildBlocks 개요 블록도 동일 카운트·동일 순서를 유지한다(두 렌더러 상호 일치 검증)
      String overview = WeeklyReportSummaryNotifier.buildBlocks(summary, "PROD").stream()
          .filter(b -> "section".equals(b.get("type")))
          .map(b -> ((java.util.Map<?, ?>) b.get("text")).get("text").toString())
          .filter(t -> t.contains("발송 성공"))
          .findFirst().orElseThrow();
      assertThat(overview).contains("발송 성공:* 2");
      assertThat(overview).contains("부분 데이터 미수집(device 지표만 비어있는 고객사): 1");
      assertThat(overview).contains("미발송:* 4");
      assertThat(overview).contains("수신자 없음(수신자 0명): 1");
      assertThat(overview).contains("데이터 미수집(job이 있으나 데이터 없음): 1");
      assertThat(overview).contains("판정 제외(prometheusJob 미설정): 1");
      assertThat(overview).contains("기타 오류로 인한 발송 실패(SMTP 실패): 1");
      assertOrdered(overview,
          "수신자 없음(수신자 0명)",
          "데이터 미수집(job이 있으나 데이터 없음)",
          "판정 제외(prometheusJob 미설정)",
          "기타 오류로 인한 발송 실패(SMTP 실패)");
    }

    /** 주어진 문자열들이 text 안에서 인자 순서대로(엄격 증가) 등장하는지 검증한다. */
    private void assertOrdered(String text, String... fragments) {
      int prev = -1;
      String prevFragment = null;
      for (String fragment : fragments) {
        int idx = text.indexOf(fragment);
        assertThat(idx)
            .withFailMessage("'%s' 를 찾지 못했거나 '%s' 보다 앞섰습니다", fragment, prevFragment)
            .isGreaterThan(prev);
        prev = idx;
        prevFragment = fragment;
      }
    }

    @Test
    @DisplayName("데이터 미수집으로 미발송한 고객사를 미수집 디바이스 명단과 함께 표기한다 (FSIF-1464)")
    void listsSkippedNoDataClients() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.skippedNoData(
          client("미수집사", false), List.of("죽은장비A", "죽은장비B")));

      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");

      assertThat(msg).contains("미발송: 1");
      assertThat(msg).contains("그 중 데이터 미수집(job이 있으나 데이터 없음): 1");
      assertThat(msg).contains("데이터 미수집으로 미발송한 고객사");
      assertThat(msg).contains("미수집 디바이스: 죽은장비A, 죽은장비B");
      // 미발송이므로 발송 성공 집계에 포함되지 않는다.
      assertThat(msg).contains("발송 성공: 0");
    }

    @Test
    @DisplayName("판정 제외(모니터링 device 전무) 고객사를 별도 미발송 사유로 표기한다 (FSIF-1464 재분류)")
    void listsSkippedUnassignedClients() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.skippedUnassigned(
          client("판정제외사", false), List.of("미설정장비A", "미설정장비B")));

      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");

      assertThat(msg).contains("미발송: 1");
      assertThat(msg).contains("그 중 판정 제외(prometheusJob 미설정): 1");
      assertThat(msg).contains("판정 제외로 미발송한 고객사");
      assertThat(msg).contains("판정 제외 디바이스: 미설정장비A, 미설정장비B");
      // '데이터 미수집'과 별도 버킷이므로 그 카운트는 0 이다.
      assertThat(msg).contains("그 중 데이터 미수집(job이 있으나 데이터 없음): 0");
      assertThat(msg).contains("발송 성공: 0");
    }

    @Test
    @DisplayName("발송된 고객사의 prometheusJob 미설정 device 단위 정보 섹션은 제거되었다 (FSIF-1464 재분류·담당자 답변 5)")
    void unassignedDeviceInfoSectionRemoved() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("하이드림사", false),
          List.of(device("정상장비", "job-1"), device("저사양기기하이드림", "")),
          reportWith(hw("job-1", 1.0, 2.0, 3.0)), result(ReportSendStatus.SUCCESS, null)));

      String msg = WeeklyReportSummaryNotifier.buildMessage(summary, "PROD");

      // 발송된 고객사이므로 발송 성공 1, 어떤 미발송 사유에도 잡히지 않는다.
      assertThat(msg).contains("발송 성공: 1");
      assertThat(msg).contains("미발송: 0");
      // device 단위 판정 제외 정보 섹션이 제거되어 미설정 device 명은 더 이상 노출되지 않는다.
      assertThat(msg).doesNotContain("저사양기기하이드림");
      assertThat(msg).doesNotContain("판정 제외로 미발송한 고객사");
      assertThat(msg).doesNotContain("발송됨 · 부분 데이터 미수집 고객사");
    }
  }

  @Nested
  @DisplayName("SMTP 에러 한글 매핑")
  class SmtpErrorMapping {

    @Test
    @DisplayName("대표 케이스를 한글 사유로 매핑한다")
    void mapsRepresentativeCases() {
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "535 5.7.8 Username and Password not accepted")).isEqualTo("인증 실패");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "550 5.1.1 User unknown; mailbox unavailable")).isEqualTo("메일박스 없음·용량초과");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "552 5.2.2 Mailbox over quota")).isEqualTo("메일박스 없음·용량초과");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "501 5.1.3 Bad recipient address syntax")).isEqualTo("수신자 주소 오류");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "554 5.7.1 Message rejected as spam")).isEqualTo("스팸 차단·거부");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "Read timed out")).isEqualTo("연결·타임아웃");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(
          "Couldn't connect to host smtp.example.com")).isEqualTo("연결·타임아웃");
    }

    @Test
    @DisplayName("미분류/빈 오류는 기타로 표시한다")
    void fallsBackForUnknown() {
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason("something weird"))
          .isEqualTo("메일 발송 오류(기타)");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason(null))
          .isEqualTo("메일 발송 오류(기타)");
      assertThat(WeeklyReportEmailErrorClassifier.toKoreanReason("  "))
          .isEqualTo("메일 발송 오류(기타)");
    }
  }

  @Nested
  @DisplayName("Block Kit 구성")
  class BlockKit {

    @Test
    @DisplayName("헤더/개요/섹션 블록과 명단을 Block Kit 으로 구성한다")
    void buildsBlocks() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("데이터없음사", false), List.of(device("죽은장비", "job-2")),
          reportWith(hw("job-2", null, null, null)), result(ReportSendStatus.SUCCESS, null)));
      summary.add(WeeklyReportDispatchOutcome.classify(
          client("송신실패사", false), List.of(), reportWith(),
          result(ReportSendStatus.FAILED, "535 authentication failed")));

      List<java.util.Map<String, Object>> blocks =
          WeeklyReportSummaryNotifier.buildBlocks(summary, "PROD");

      assertThat(blocks).isNotEmpty();
      assertThat(blocks.get(0)).containsEntry("type", "header");
      String flattened = blocks.toString();
      assertThat(flattened).contains("주간 리포트 발송 결과 [PROD]");
      assertThat(flattened).contains("데이터 미수집 디바이스: 죽은장비");
      assertThat(flattened).contains("인증 실패");
      assertThat(flattened).contains("divider");
    }

    @Test
    @DisplayName("데이터 미수집 미발송(SKIPPED_NO_DATA) 고객사도 Block Kit 명단으로 렌더링한다 (FSIF-1464)")
    void rendersSkippedNoDataInBlocks() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.skippedNoData(
          client("미수집사", false), List.of("죽은장비A", "죽은장비B")));

      List<java.util.Map<String, Object>> blocks =
          WeeklyReportSummaryNotifier.buildBlocks(summary, "PROD");

      String flattened = blocks.toString();
      assertThat(flattened).contains("그 중 데이터 미수집(job이 있으나 데이터 없음): 1");
      assertThat(flattened).contains("데이터 미수집으로 미발송한 고객사 — 1곳");
      assertThat(flattened).contains("미수집 디바이스: 죽은장비A, 죽은장비B");
    }

    @Test
    @DisplayName("명단이 3000자 제한을 넘으면 여러 section 블록으로 분할한다")
    void splitsLongLists() {
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      for (int i = 0; i < 200; i++) {
        summary.add(WeeklyReportDispatchOutcome.classify(
            client("데이터없음사-" + i, false), List.of(device("죽은장비-" + i, "job-" + i)),
            reportWith(hw("job-" + i, null, null, null)), result(ReportSendStatus.SUCCESS, null)));
      }

      List<java.util.Map<String, Object>> blocks =
          WeeklyReportSummaryNotifier.buildBlocks(summary, "PROD");

      long dataSections = blocks.stream()
          .filter(b -> "section".equals(b.get("type")))
          .map(b -> ((java.util.Map<?, ?>) b.get("text")).get("text").toString())
          .filter(t -> t.contains("데이터없음사-"))
          .count();
      assertThat(dataSections).isGreaterThan(1);
    }

    @Test
    @DisplayName("단일 라인 하나가 3000자 제한을 넘으면 그 라인을 하드 분할해 어떤 section 도 상한을 넘기지 않는다")
    void hardSplitsSingleOversizedLine() {
      // 판정 제외 고객사의 device 를 대량으로 붙여 명단 라인 하나("1. 고객사 — 판정 제외 디바이스: dev1, dev2, …")를 3000자 이상으로 만든다
      java.util.List<String> devices = new java.util.ArrayList<>();
      for (int i = 0; i < 400; i++) {
        devices.add("장치명이제법긴디바이스-" + i);   // 한 줄에 전부 join
      }
      WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(start, end);
      summary.add(WeeklyReportDispatchOutcome.skippedUnassigned(client("대형고객사", false), devices));

      List<java.util.Map<String, Object>> blocks =
          WeeklyReportSummaryNotifier.buildBlocks(summary, "PROD");

      // 어떤 section mrkdwn 블록도 Slack 3000자 제한(여유분 포함 2900) 을 넘지 않아야 payload 가 거부되지 않는다
      blocks.stream()
          .filter(b -> "section".equals(b.get("type")))
          .map(b -> ((java.util.Map<?, ?>) b.get("text")).get("text").toString())
          .forEach(t -> assertThat(t.length()).isLessThanOrEqualTo(2900));
    }
  }
}
