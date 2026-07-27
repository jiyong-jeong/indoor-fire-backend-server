package com.alchera.indoor_fire.e2e;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.service.report.PrometheusClient;
import org.mockito.Mockito;

class PrometheusTargetE2ETest extends BaseE2ETest {

  @MockBean private PrometheusClient prometheusClient;

  private static final String JOB_LINKED_UP   = "e2e-job-linked-up";
  private static final String JOB_LINKED_DOWN = "e2e-job-linked-down";
  private static final String JOB_ORPHAN_UP   = "e2e-job-orphan-up";

  private Client clientA;
  private String token;

  @BeforeEach
  void seedTargetsAndDevices() {
    clientA = createClient("ptg-a");

    // DB 에 두 device 등록 — 하나는 Prometheus 에서 up, 하나는 down
    createDevice(clientA, JOB_LINKED_UP);
    createDevice(clientA, JOB_LINKED_DOWN);
    // JOB_ORPHAN_UP 은 DB 에 없음 — Prometheus 에만 존재하는 orphan target

    token = adminToken();

    Mockito.when(prometheusClient.getAllTargets()).thenReturn(List.of(
        target(JOB_LINKED_UP,   "192.0.2.1:9100", "up",   null),
        target(JOB_LINKED_DOWN, "192.0.2.2:9100", "down", "connection refused"),
        target(JOB_ORPHAN_UP,   "192.0.2.3:9100", "up",   null)
    ));

    // 기본 stub: 매칭 안 되면 null (= normal)
    lenient().when(prometheusClient.getMemUsageGiB(anyString())).thenReturn("0 GiB");
    lenient().when(prometheusClient.getMemTotalGiB(anyString())).thenReturn("0 GiB");
    lenient().when(prometheusClient.getStorageTotalGiB(anyString())).thenReturn("0 GiB");

    // JOB_LINKED_UP → normal (모든 리소스 < 70)
    Mockito.when(prometheusClient.getWeeklyAvgCpu(JOB_LINKED_UP)).thenReturn(40.0);
    Mockito.when(prometheusClient.getWeeklyAvgMem(JOB_LINKED_UP)).thenReturn(30.0);
    Mockito.when(prometheusClient.getWeeklyAvgStorage(JOB_LINKED_UP)).thenReturn(20.0);

    // JOB_LINKED_DOWN → caution (CPU 75 >= 70)
    Mockito.when(prometheusClient.getWeeklyAvgCpu(JOB_LINKED_DOWN)).thenReturn(75.0);
    Mockito.when(prometheusClient.getWeeklyAvgMem(JOB_LINKED_DOWN)).thenReturn(30.0);
    Mockito.when(prometheusClient.getWeeklyAvgStorage(JOB_LINKED_DOWN)).thenReturn(20.0);

    // JOB_ORPHAN_UP → warning (storage 90 > 85)
    Mockito.when(prometheusClient.getWeeklyAvgCpu(JOB_ORPHAN_UP)).thenReturn(40.0);
    Mockito.when(prometheusClient.getWeeklyAvgMem(JOB_ORPHAN_UP)).thenReturn(30.0);
    Mockito.when(prometheusClient.getWeeklyAvgStorage(JOB_ORPHAN_UP)).thenReturn(90.0);
  }

  private Map<String, Object> target(String job, String instance, String health, String lastError) {
    return Map.of(
        "labels", Map.of("job", job, "instance", instance),
        "health", health,
        "scrapeUrl", "http://" + instance + "/metrics",
        "scrapePool", job,
        "lastScrape", "2026-05-15T00:00:00Z",
        "lastScrapeDuration", 0.012,
        "lastError", lastError == null ? "" : lastError
    );
  }

  @Test
  @DisplayName("전체 조회 — Prometheus 에 있는 모든 target 반환 (DB 매핑 여부 무관)")
  void list_all_returnsEveryTarget() throws Exception {
    mockMvc.perform(get("/admin/report/prometheus-targets")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalTargets").value(3))
        .andExpect(jsonPath("$.summary.upCount").value(2))
        .andExpect(jsonPath("$.summary.downCount").value(1))
        .andExpect(jsonPath("$.summary.linkedCount").value(2))
        .andExpect(jsonPath("$.summary.orphanCount").value(1))
        .andExpect(jsonPath("$.summary.normalCount").value(1))
        .andExpect(jsonPath("$.summary.cautionCount").value(1))
        .andExpect(jsonPath("$.summary.warningCount").value(1))
        .andExpect(jsonPath("$.items.length()").value(3))
        .andExpect(jsonPath("$.items[?(@.job == '" + JOB_LINKED_UP   + "')].status").value("normal"))
        .andExpect(jsonPath("$.items[?(@.job == '" + JOB_LINKED_DOWN + "')].status").value("caution"))
        .andExpect(jsonPath("$.items[?(@.job == '" + JOB_ORPHAN_UP   + "')].status").value("warning"))
        .andExpect(jsonPath("$.items[?(@.job == '" + JOB_LINKED_UP   + "')].cpu").value(40.0));
  }

  @Test
  @DisplayName("health=down 필터 — down 인 target 만 반환")
  void list_filterByHealthDown() throws Exception {
    mockMvc.perform(get("/admin/report/prometheus-targets")
            .param("health", "down")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalTargets").value(1))
        .andExpect(jsonPath("$.summary.downCount").value(1))
        .andExpect(jsonPath("$.items[0].job").value(JOB_LINKED_DOWN))
        .andExpect(jsonPath("$.items[0].lastError").value("connection refused"));
  }

  @Test
  @DisplayName("linked=false 필터 — DB 미매핑 orphan target 만 반환")
  void list_filterByOrphan() throws Exception {
    mockMvc.perform(get("/admin/report/prometheus-targets")
            .param("linked", "false")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalTargets").value(1))
        .andExpect(jsonPath("$.summary.orphanCount").value(1))
        .andExpect(jsonPath("$.items[0].job").value(JOB_ORPHAN_UP))
        .andExpect(jsonPath("$.items[0].linkedDeviceId").doesNotExist());
  }

  @Test
  @DisplayName("linked=true — DB 매핑된 target 만 반환, client/device 정보 enrich")
  void list_filterByLinked_enrichesDbInfo() throws Exception {
    mockMvc.perform(get("/admin/report/prometheus-targets")
            .param("linked", "true")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalTargets").value(2))
        .andExpect(jsonPath("$.summary.linkedCount").value(2))
        .andExpect(jsonPath(
            "$.items[?(@.job == '" + JOB_LINKED_UP + "')].linkedClientId").exists())
        .andExpect(jsonPath(
            "$.items[?(@.job == '" + JOB_LINKED_UP + "')].linkedClientName").exists());
  }

  @Test
  @DisplayName("토큰 없으면 거부")
  void list_withoutToken_isRejected() throws Exception {
    mockMvc.perform(get("/admin/report/prometheus-targets"))
        .andExpect(status().is4xxClientError());
  }
}
