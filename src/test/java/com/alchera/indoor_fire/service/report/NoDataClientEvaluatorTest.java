package com.alchera.indoor_fire.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.service.report.NoDataClientEvaluator.NoDataDecision;
import com.alchera.indoor_fire.service.report.PrometheusClient.TargetHealth;

@DisplayName("데이터 미수집 고객사 판정(FSIF-1464)")
class NoDataClientEvaluatorTest {

  private Device device(String name, String job) {
    Device d = new Device();
    d.setName(name);
    d.setPrometheusJob(job);
    return d;
  }

  private HwUnit hw(String job, Double cpu, Double mem, Double storage) {
    return HwUnit.builder().id(job).cpu(cpu).mem(mem).storage(storage).build();
  }

  private WeeklyReportDto report(HwUnit... units) {
    return WeeklyReportDto.builder().hwUnits(List.of(units)).build();
  }

  @Test
  @DisplayName("7일 지표가 모두 null 이고 target 도 up 이 아니면 미수집(다른 target 은 up 이라 신호 신뢰 가능)")
  void noDataWhenHwNullAndTargetDown() {
    // Prometheus 는 정상 동작 중(다른 job 이 up) — 이 device 의 down 을 신뢰할 수 있다.
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("dev-1", "job-1")),
        report(hw("job-1", null, null, null)),
        new TargetHealth(true, Set.of("job-healthy-elsewhere")));

    assertThat(d.isNoData()).isTrue();
    assertThat(d.getNoDataDevices()).containsExactly("dev-1");
  }

  @Test
  @DisplayName("7일 지표가 하나라도 있으면(신호 a 수집) 미수집 아님")
  void notNoDataWhenAnyHwPresent() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("dev-1", "job-1")),
        report(hw("job-1", null, null, 40.0)),
        new TargetHealth(true, Set.of("job-healthy-elsewhere")));

    assertThat(d.isNoData()).isFalse();
  }

  @Test
  @DisplayName("target 이 up 이면(신호 b 수집) 7일 지표가 null 이어도 미수집 아님")
  void notNoDataWhenTargetUp() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("dev-1", "job-1")),
        report(hw("job-1", null, null, null)),
        new TargetHealth(true, Set.of("job-1")));

    assertThat(d.isNoData()).isFalse();
  }

  @Test
  @DisplayName("여러 device 중 하나라도 미수집이면(부분 미수집) 고객사 제외 대상")
  void noDataWhenAnyDevicePartiallyUncollected() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("정상장비", "job-1"), device("죽은장비", "job-2")),
        report(hw("job-1", 10.0, 20.0, 30.0), hw("job-2", null, null, null)),
        new TargetHealth(true, Set.of("job-1")));

    assertThat(d.isNoData()).isTrue();
    // 모니터링 device 가 있는 '데이터 미수집'이므로 판정 제외(unassigned)가 아니다.
    assertThat(d.isUnassigned()).isFalse();
    assertThat(d.getNoDataDevices()).containsExactly("죽은장비");
  }

  @Test
  @DisplayName("모니터링 device(데이터 있음)와 미설정 device 가 섞이면 미설정 device 는 판정에서 무시하고 발송한다")
  void ignoresUnassignedDevicesWhenMonitoredHasData() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("정상장비", "job-1"), device("미설정장비", null)),
        report(hw("job-1", 10.0, 20.0, 30.0)),
        new TargetHealth(true, Set.of("job-1")));

    assertThat(d.isNoData()).isFalse();
    assertThat(d.getNoDataDevices()).isEmpty();
  }

  @Test
  @DisplayName("모니터링 대상 device 가 하나도 없어 HW 가 항상 비는 '판정제외' 고객사는 발송 제외한다(FSIF-1464 후속·옵션 A)")
  void noDataWhenClientHasNoMonitoredDevice() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("미설정장비", null), device("빈문자열장비", "")),
        report(),   // hwUnits 없음 → empty HW view
        new TargetHealth(true, Set.of("job-healthy-elsewhere")));

    assertThat(d.isNoData()).isTrue();
    // 모니터링 device 가 전무한 '판정 제외' 케이스 — 요약 노티에서 별도 버킷으로 집계된다.
    assertThat(d.isUnassigned()).isTrue();
    assertThat(d.getNoDataDevices()).containsExactly("미설정장비", "빈문자열장비");
  }

  @Test
  @DisplayName("'판정제외' 고객사 제외는 Prometheus health 와 무관하다(조회 실패/신호 없음이어도 제외)")
  void excludesNoMonitoredDeviceClientRegardlessOfHealth() {
    List<Device> devices = List.of(device("미설정장비", null));

    NoDataDecision unreachable = NoDataClientEvaluator.evaluate(devices, report(), new TargetHealth(false, Set.of()));
    NoDataDecision noHealth = NoDataClientEvaluator.evaluate(devices, report(), null);

    assertThat(unreachable.isNoData()).isTrue();
    assertThat(noHealth.isNoData()).isTrue();
  }

  @Test
  @DisplayName("삭제된 device(_deleted_ 마커/플래그)는 판정에서 제외한다")
  void ignoresDeletedDevices() {
    Device flagged = device("dev-flag", "job-flag");
    flagged.setIsDeleted(true);
    Device renamed = device("AdminAccount_86634_deleted_2025-06-02", "job-renamed");

    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(flagged, renamed),
        report(hw("job-flag", null, null, null), hw("job-renamed", null, null, null)),
        new TargetHealth(true, Set.of("job-healthy-elsewhere")));

    assertThat(d.isNoData()).isFalse();
  }

  @Test
  @DisplayName("Prometheus 조회 실패(reachable=false)면 판정을 보류한다(미수집 아님)")
  void withholdsWhenUnreachable() {
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("dev-1", "job-1")),
        report(hw("job-1", null, null, null)),
        new TargetHealth(false, Set.of()));

    assertThat(d.isNoData()).isFalse();
  }

  @Test
  @DisplayName("조회는 됐으나 up 인 target 이 하나도 없으면(전체 스크레이프 장애 추정) 판정을 보류한다 — 안전장치(FSIF-1464 리뷰 반영)")
  void withholdsWhenNoTargetIsUp() {
    // reachable=true 지만 healthyJobs 가 비어 있음: "Prometheus 는 살아있으나 전 타깃 down" 지속 장애.
    // 이 신호를 그대로 믿으면 다수 고객사가 조용히 미발송되므로 판정을 보류(발송 유지)한다.
    NoDataDecision d = NoDataClientEvaluator.evaluate(
        List.of(device("dev-1", "job-1"), device("dev-2", "job-2")),
        report(hw("job-1", null, null, null), hw("job-2", null, null, null)),
        new TargetHealth(true, Set.of()));

    assertThat(d.isNoData()).isFalse();
    assertThat(d.getNoDataDevices()).isEmpty();
  }
}
