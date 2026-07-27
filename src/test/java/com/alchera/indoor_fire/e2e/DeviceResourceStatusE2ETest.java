package com.alchera.indoor_fire.e2e;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.service.report.PrometheusClient;

class DeviceResourceStatusE2ETest extends BaseE2ETest {

  @MockBean private PrometheusClient prometheusClient;

  private static final String JOB_NORMAL  = "e2e-job-normal";
  private static final String JOB_CAUTION = "e2e-job-caution";
  private static final String JOB_WARNING = "e2e-job-warning";

  private Client clientA;
  private Client clientB;
  private String token;

  @BeforeEach
  void seedDevicesAndStubMetrics() {
    clientA = createClient("res-a");
    clientB = createClient("res-b");

    createDevice(clientA, JOB_NORMAL);
    createDevice(clientA, JOB_CAUTION);
    createDevice(clientB, JOB_WARNING);

    token = adminToken();

    // Default safe stub: prometheusJob 매칭 안 되면 null 반환 (= normal 취급)
    lenient().when(prometheusClient.getMemUsageGiB(anyString())).thenReturn("0 GiB");
    lenient().when(prometheusClient.getMemTotalGiB(anyString())).thenReturn("0 GiB");
    lenient().when(prometheusClient.getStorageTotalGiB(anyString())).thenReturn("0 GiB");

    // normal: 모든 리소스 < 70
    when(prometheusClient.getWeeklyAvgCpu(JOB_NORMAL)).thenReturn(50.0);
    when(prometheusClient.getWeeklyAvgMem(JOB_NORMAL)).thenReturn(40.0);
    when(prometheusClient.getWeeklyAvgStorage(JOB_NORMAL)).thenReturn(30.0);

    // caution: CPU 75 (>= 70), 나머지는 normal 범위
    when(prometheusClient.getWeeklyAvgCpu(JOB_CAUTION)).thenReturn(75.0);
    when(prometheusClient.getWeeklyAvgMem(JOB_CAUTION)).thenReturn(40.0);
    when(prometheusClient.getWeeklyAvgStorage(JOB_CAUTION)).thenReturn(30.0);

    // warning: storage 90 (> 85)
    when(prometheusClient.getWeeklyAvgCpu(JOB_WARNING)).thenReturn(50.0);
    when(prometheusClient.getWeeklyAvgMem(JOB_WARNING)).thenReturn(40.0);
    when(prometheusClient.getWeeklyAvgStorage(JOB_WARNING)).thenReturn(90.0);
  }

  @Test
  @DisplayName("전체 조회 — 3 device 가 normal/caution/warning 으로 분류, summary 카운트 일치")
  void list_all_groupsByStatus() throws Exception {
    mockMvc.perform(get("/admin/report/resource-status")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalDevices").value(3))
        .andExpect(jsonPath("$.summary.normalCount").value(1))
        .andExpect(jsonPath("$.summary.cautionCount").value(1))
        .andExpect(jsonPath("$.summary.warningCount").value(1))
        .andExpect(jsonPath("$.items.length()").value(3));
  }

  @Test
  @DisplayName("status=warning 필터 — warning 1건만 반환")
  void list_filterByWarning_returnsOnlyWarning() throws Exception {
    mockMvc.perform(get("/admin/report/resource-status")
            .param("status", "warning")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalDevices").value(1))
        .andExpect(jsonPath("$.summary.warningCount").value(1))
        .andExpect(jsonPath("$.items[0].status").value("warning"))
        .andExpect(jsonPath("$.items[0].prometheusJob").value(JOB_WARNING));
  }

  @Test
  @DisplayName("clientId 필터 — 해당 client 의 device 만 반환")
  void list_filterByClient_returnsOnlyClientDevices() throws Exception {
    mockMvc.perform(get("/admin/report/resource-status")
            .param("clientId", clientA.getId().toString())
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalDevices").value(2))
        .andExpect(jsonPath("$.items[?(@.clientId == '" + clientA.getId() + "')]", hasSize(2)))
        .andExpect(jsonPath("$.items[?(@.clientId == '" + clientB.getId() + "')]", hasSize(0)));
  }

  @Test
  @DisplayName("clientId + status 동시 필터")
  void list_filterByClientAndStatus_combined() throws Exception {
    mockMvc.perform(get("/admin/report/resource-status")
            .param("clientId", clientA.getId().toString())
            .param("status", "caution")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.totalDevices").value(1))
        .andExpect(jsonPath("$.items[0].prometheusJob").value(JOB_CAUTION))
        .andExpect(jsonPath("$.items[0].status").value("caution"));
  }

  @Test
  @DisplayName("prometheusJob null 인 device 는 제외")
  void list_excludesDevicesWithoutPrometheusJob() throws Exception {
    Client other = createClient("res-c");
    createDevice(other, null); // job 없음 → 결과에서 빠져야 함

    mockMvc.perform(get("/admin/report/resource-status")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        // 여전히 3건만 (other 의 device 는 제외)
        .andExpect(jsonPath("$.summary.totalDevices").value(3));
  }

  @Test
  @DisplayName("토큰 없으면 거부")
  void list_withoutToken_isRejected() throws Exception {
    mockMvc.perform(get("/admin/report/resource-status"))
        .andExpect(status().is4xxClientError());
  }
}
