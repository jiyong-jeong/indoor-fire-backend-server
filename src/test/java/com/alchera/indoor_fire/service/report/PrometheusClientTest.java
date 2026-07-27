package com.alchera.indoor_fire.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import com.alchera.indoor_fire.service.report.PrometheusClient.TargetHealth;

/**
 * /api/v1/targets(activeTargets) 응답을 target health 스냅샷으로 변환하는 파싱 로직 검증(FSIF-1464 리뷰 반영).
 *
 * activeTargets(?state=active)에는 health=down 인 target 도 함께 담겨 오므로, healthyJobs 에는 up 인 job 만
 * 담기고 reachable/hasHealthySignal 이 의도대로 유도되는지 — 특히 "전 타깃 down" 케이스 — 를 확인한다.
 */
@DisplayName("PrometheusClient — target health 파싱(FSIF-1464) · CPU 사용률 쿼리/클램프(FSIF-1491)")
class PrometheusClientTest {

  private Map<String, Object> target(String job, String health) {
    Map<String, Object> labels = new LinkedHashMap<>();
    labels.put("job", job);
    Map<String, Object> t = new LinkedHashMap<>();
    t.put("labels", labels);
    t.put("health", health);
    return t;
  }

  @Test
  @DisplayName("up 인 target 의 job 만 healthyJobs 에 담고 down 은 제외한다")
  void keepsOnlyUpJobs() {
    List<Map<String, Object>> targets = List.of(
        target("job-up", "up"),
        target("job-down", "down"),
        target("job-unknown", "unknown"));

    TargetHealth health = PrometheusClient.toTargetHealth(targets);

    assertThat(health.reachable()).isTrue();
    assertThat(health.healthyJobs()).containsExactly("job-up");
    assertThat(health.hasHealthySignal()).isTrue();
  }

  @Test
  @DisplayName("전 타깃이 down 이면 reachable 은 true 지만 healthyJobs 는 비어 hasHealthySignal 이 false 다(안전장치 발동 조건)")
  void allTargetsDownYieldsNoHealthySignal() {
    List<Map<String, Object>> targets = List.of(
        target("job-a", "down"),
        target("job-b", "down"));

    TargetHealth health = PrometheusClient.toTargetHealth(targets);

    // reachable 만으로는 전체 스크레이프 장애를 걸러내지 못한다 — hasHealthySignal 로 판정을 보류해야 한다.
    assertThat(health.reachable()).isTrue();
    assertThat(health.healthyJobs()).isEmpty();
    assertThat(health.hasHealthySignal()).isFalse();
  }

  @Test
  @DisplayName("active target 이 하나도 없으면 reachable=false 로 판정을 보류한다")
  void emptyTargetsIsUnreachable() {
    TargetHealth health = PrometheusClient.toTargetHealth(List.of());

    assertThat(health.reachable()).isFalse();
    assertThat(health.hasHealthySignal()).isFalse();
  }

  @Test
  @DisplayName("null 목록/원소·labels 누락·job 공백 등 비정상 응답에도 NPE 없이 안전하게 처리한다")
  void handlesMalformedEntries() {
    assertThat(PrometheusClient.toTargetHealth(null).reachable()).isFalse();

    List<Map<String, Object>> targets = new ArrayList<>();
    targets.add(null);                              // null 원소
    targets.add(new LinkedHashMap<>());             // labels 없음
    Map<String, Object> blankJob = new LinkedHashMap<>();
    Map<String, Object> blankLabels = new LinkedHashMap<>();
    blankLabels.put("job", "  ");
    blankJob.put("labels", blankLabels);
    blankJob.put("health", "up");
    targets.add(blankJob);                          // job 공백 → 제외
    targets.add(target("job-up", "up"));

    TargetHealth health = PrometheusClient.toTargetHealth(targets);

    assertThat(health.reachable()).isTrue();        // 원소가 있으므로 조회 성공으로 본다
    assertThat(health.healthyJobs()).containsExactly("job-up");
  }

  // ── FSIF-1491: CPU 사용률 음수 표기 ────────────────────────────────

  @Test
  @DisplayName("CPU 쿼리는 irate 대신 rate 를 쓰고 100- 반전을 subquery 안에서 수행한다")
  void cpuQueryAveragesPerSampleUsage() {
    String query = PrometheusClient.weeklyAvgCpuQuery("box-01");

    assertThat(query).isEqualTo(
        "avg_over_time((100 - avg(rate(node_cpu_seconds_total{job=\"box-01\",mode=\"idle\"}[5m])) * 100)[7d:5m])");
    // irate 는 재부팅 시 카운터 리셋을 스파이크로 되돌려 주간 평균을 음수로 끌어내린다 — 재도입 방지
    assertThat(query).doesNotContain("irate(");
    // 반전이 avg_over_time 바깥에 있으면 스파이크 한 번이 주간 값 전체를 오염시킨다
    assertThat(query).doesNotStartWith("100 - ");
  }

  @Test
  @DisplayName("음수 사용률은 0 으로 클램프한다(재부팅 스파이크 안전망)")
  void clampsNegativeToZero() {
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", -3900.0)).isEqualTo(0.0);
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", -2.0)).isEqualTo(0.0);
  }

  @Test
  @DisplayName("100 초과 사용률은 100 으로 클램프한다")
  void clampsAboveHundred() {
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", 120.5)).isEqualTo(100.0);
  }

  @Test
  @DisplayName("0~100 범위의 정상값과 경계값은 그대로 통과시킨다")
  void keepsValuesInRange() {
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", 0.0)).isEqualTo(0.0);
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", 37.42)).isEqualTo(37.42);
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", 100.0)).isEqualTo(100.0);
  }

  @Test
  @DisplayName("조회 실패/무결과(null)는 클램프하지 않고 그대로 둬 상위 fail-open 처리를 유지한다")
  void passesThroughNull() {
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", null)).isNull();
  }

  @Test
  @DisplayName("NaN/Inf 는 0 으로 뭉개지 않고 값 없음(null)으로 넘긴다")
  void treatsNonFiniteAsNoValue() {
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", Double.NaN)).isNull();
    assertThat(PrometheusClient.clampPercent("cpu", "box-01", Double.POSITIVE_INFINITY)).isNull();
  }

  /**
   * 쿼리와 클램프가 getWeeklyAvgCpu() 안에서 실제로 연결돼 있는지 확인한다(리뷰 반영).
   * 두 조각을 따로만 검증하면 결합부에서 clampPercent 래핑이 빠져도 테스트가 전부 통과한다.
   */
  @Test
  @DisplayName("getWeeklyAvgCpu 는 조회 결과에 클램프를 실제로 적용한다")
  void weeklyAvgCpuClampsResponse() {
    PrometheusClient client = new PrometheusClient();
    ReflectionTestUtils.setField(client, "grafanaUrl", "http://grafana.test");
    ReflectionTestUtils.setField(client, "datasourceId", 1);
    ReflectionTestUtils.setField(client, "username", "user");
    ReflectionTestUtils.setField(client, "password", "pass");

    RestTemplate restTemplate = (RestTemplate) ReflectionTestUtils.getField(client, "restTemplate");
    MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    server.expect(requestTo(containsString("rate(node_cpu_seconds_total")))
        .andRespond(withSuccess(
            "{\"data\":{\"result\":[{\"value\":[1750000000,\"-3900\"]}]}}",
            MediaType.APPLICATION_JSON));

    assertThat(client.getWeeklyAvgCpu("box-01")).isEqualTo(0.0);
    server.verify();
  }
}
