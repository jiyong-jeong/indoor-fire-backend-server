package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.AutoThresholdHistoryRepository;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.slack.SlackService;

/**
 * FSIF-1478: Auto Threshold 이력 기록 + 조회 API E2E.
 * - CameraService.updateCameraThreshold(AUTO) / updateCamera(MANUAL) 호출 시 이력이 DB 에 적재되는지
 * - 상한 도달 시 monitoring Slack 발송 여부
 * - GET /admin/camera/threshold/history 필터/페이지네이션
 */
class AutoThresholdHistoryE2ETest extends BaseE2ETest {

  @Autowired private AutoThresholdHistoryRepository thresholdHistoryRepository;
  @Autowired private CameraRepository cameraRepository;
  @Autowired private CameraService cameraService;

  @MockBean private SlackService slackService;

  private Client client;
  private Device device;
  private Camera camera;
  private String token;

  @BeforeEach
  void seedFixture() {
    jdbcTemplate.execute("TRUNCATE TABLE auto_threshold_history RESTART IDENTITY CASCADE");
    client = createClient("thr");
    device = createDevice(client, "e2e-thr-job-" + UUID.randomUUID().toString().substring(0, 8));
    camera = createCamera(device, 0.1, true);
    token = adminToken();
  }

  private Camera createCamera(Device device, double threshold, boolean autoAdjust) {
    Camera c = new Camera();
    c.setDevice(device);
    c.setStatus(true);
    c.setName("e2e-cam-" + UUID.randomUUID().toString().substring(0, 8));
    c.setDescription("e2e threshold camera");
    c.setEventThreshold(threshold);
    c.setIsAutoThresholdAdjustment(autoAdjust);
    return cameraRepository.save(c);
  }

  // ----- 기록: AUTO -----

  @Test
  @DisplayName("updateCameraThreshold(AUTO) — 이력 1건 저장(before/after, 카메라 식별자 포함)")
  void autoAdjust_recordsHistory() throws Exception {
    cameraService.updateCameraThreshold(camera.getId(), 0.15);

    List<AutoThresholdHistory> rows = thresholdHistoryRepository.findAll();
    assertThat(rows).hasSize(1);
    AutoThresholdHistory h = rows.get(0);
    assertThat(h.getChangeSource()).isEqualTo(ThresholdChangeSource.AUTO);
    assertThat(h.getCameraId()).isEqualTo(camera.getId());
    assertThat(h.getDeviceId()).isEqualTo(device.getId());
    assertThat(h.getClientId()).isEqualTo(client.getId());
    assertThat(h.getBeforeThreshold()).isEqualTo(0.1);
    assertThat(h.getAfterThreshold()).isEqualTo(0.15);
    assertThat(h.getReachedMax()).isFalse();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("AUTO 로 상한(1.0) 도달 상승 — reachedMax=true + monitoring Slack 발송")
  void autoAdjust_riseToMax_sendsSlack() throws Exception {
    Camera high = createCamera(device, 0.98, true);

    cameraService.updateCameraThreshold(high.getId(), 1.0);

    AutoThresholdHistory h = thresholdHistoryRepository.findAll().get(0);
    assertThat(h.getAfterThreshold()).isEqualTo(1.0);
    assertThat(h.getReachedMax()).isTrue();
    verify(slackService, times(1)).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("AUTO 이미 상한(1.0→1.0) clamp — 이력은 남기고 Slack 은 미발송")
  void autoAdjust_alreadyAtMax_recordsNoSlack() throws Exception {
    Camera maxed = createCamera(device, 1.0, true);

    cameraService.updateCameraThreshold(maxed.getId(), 1.05); // 범위 초과 → 1.0 clamp

    AutoThresholdHistory h = thresholdHistoryRepository.findAll().get(0);
    assertThat(h.getAfterThreshold()).isEqualTo(1.0);
    assertThat(h.getReachedMax()).isTrue();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  // ----- 기록: MANUAL -----

  @Test
  @DisplayName("updateCamera(수동 threshold 변경) — MANUAL 이력 저장")
  void manualUpdate_recordsHistory() throws Exception {
    cameraService.updateCamera(
        camera.getId(), null, null, null, null, null, null, null,
        0.5, null, null, null, null);

    List<AutoThresholdHistory> rows = thresholdHistoryRepository.findAll();
    assertThat(rows).hasSize(1);
    AutoThresholdHistory h = rows.get(0);
    assertThat(h.getChangeSource()).isEqualTo(ThresholdChangeSource.MANUAL);
    assertThat(h.getBeforeThreshold()).isEqualTo(0.1);
    assertThat(h.getAfterThreshold()).isEqualTo(0.5);
  }

  @Test
  @DisplayName("updateCamera 에서 threshold 미지정 — 이력 없음")
  void manualUpdate_withoutThreshold_noHistory() throws Exception {
    cameraService.updateCamera(
        camera.getId(), null, "e2e-renamed", null, null, null, null, null,
        null, null, null, null, null);

    assertThat(thresholdHistoryRepository.findAll()).isEmpty();
  }

  @Test
  @DisplayName("updateCamera 에서 threshold 가 기존 값과 동일 — 실제 변경 없으므로 이력 없음")
  void manualUpdate_unchangedThreshold_noHistory() throws Exception {
    // 시드 카메라의 현재 threshold(0.1)를 그대로 다시 전달 — BackOffice 가 현재 값을 항상 실어 보내는 케이스.
    cameraService.updateCamera(
        camera.getId(), null, null, null, null, null, null, null,
        0.1, null, null, null, null);

    assertThat(thresholdHistoryRepository.findAll()).isEmpty();
  }

  // ----- 조회 API -----

  @Test
  @DisplayName("GET /history?clientId — 해당 client 이력만, adjustedAt DESC")
  void list_filterByClientId() throws Exception {
    seedHistory(client.getId(), device.getId(), camera.getId(), ThresholdChangeSource.AUTO, 0.1, 0.15);
    // 다른 client 이력
    Client other = createClient("other");
    seedHistory(other.getId(), null, null, ThresholdChangeSource.MANUAL, 0.2, 0.3);

    mockMvc.perform(get("/admin/camera/threshold/history")
            .param("clientId", client.getId().toString())
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].clientId").value(client.getId().toString()))
        .andExpect(jsonPath("$.items[0].changeSource").value("AUTO"));
  }

  @Test
  @DisplayName("GET /history?cameraId — 해당 camera 이력만")
  void list_filterByCameraId() throws Exception {
    Camera otherCamera = createCamera(device, 0.1, true);
    seedHistory(client.getId(), device.getId(), camera.getId(), ThresholdChangeSource.AUTO, 0.1, 0.15);
    seedHistory(client.getId(), device.getId(), otherCamera.getId(), ThresholdChangeSource.AUTO, 0.1, 0.15);

    mockMvc.perform(get("/admin/camera/threshold/history")
            .param("cameraId", camera.getId().toString())
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].cameraId").value(camera.getId().toString()));
  }

  @Test
  @DisplayName("GET /history?changeSource=MANUAL — 해당 출처만")
  void list_filterByChangeSource() throws Exception {
    seedHistory(client.getId(), device.getId(), camera.getId(), ThresholdChangeSource.AUTO, 0.1, 0.15);
    seedHistory(client.getId(), device.getId(), camera.getId(), ThresholdChangeSource.MANUAL, 0.15, 0.5);

    mockMvc.perform(get("/admin/camera/threshold/history")
            .param("changeSource", "MANUAL")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].changeSource").value("MANUAL"));
  }

  @Test
  @DisplayName("GET /history 페이지 메타 정상")
  void list_paginationMeta() throws Exception {
    seedHistory(client.getId(), device.getId(), camera.getId(), ThresholdChangeSource.AUTO, 0.1, 0.15);

    mockMvc.perform(get("/admin/camera/threshold/history")
            .param("size", "5")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(5))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  private void seedHistory(UUID clientId, UUID deviceId, UUID cameraId,
      ThresholdChangeSource source, Double before, Double after) {
    AutoThresholdHistory h = new AutoThresholdHistory();
    h.setClientId(clientId);
    h.setDeviceId(deviceId);
    h.setCameraId(cameraId);
    h.setCameraName("e2e-seed");
    h.setBeforeThreshold(before);
    h.setAfterThreshold(after);
    h.setChangeSource(source);
    h.setReachedMax(after != null && after >= 1.0);
    h.setAdjustedAt(LocalDateTime.now());
    thresholdHistoryRepository.save(h);
  }
}
