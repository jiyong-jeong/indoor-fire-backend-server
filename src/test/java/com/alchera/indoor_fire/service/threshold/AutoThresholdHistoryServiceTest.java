package com.alchera.indoor_fire.service.threshold;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.AutoThresholdHistoryRepository;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.service.slack.SlackService;

/**
 * FSIF-1478: Auto Threshold 이력 기록 로직 단위 검증(기록 내용 위주).
 * - AUTO/MANUAL 출처 기록, before/after 저장, 카메라 식별 UUID(nullable) 추출
 * - 상한(1.0) 도달 시 Slack 알람 조건 (AUTO 상승 도달일 때만)
 * - clamp no-op(값 변화 없음)도 이력을 남긴다
 *
 * 저장 실패가 호출측 트랜잭션을 오염시키지 않는 '격리' 검증은 실제 프록시/트랜잭션이 도는
 * {@code AutoThresholdHistoryFailureIsolationE2ETest} 에서 수행한다.
 */
class AutoThresholdHistoryServiceTest {

  private final AutoThresholdHistoryRepository repository = mock(AutoThresholdHistoryRepository.class);
  private final SlackService slackService = mock(SlackService.class);
  private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
  private final AutoThresholdHistoryService service =
      new AutoThresholdHistoryService(repository, slackService, transactionManager);

  {
    // TransactionTemplate 이 콜백을 실행하도록 non-null 트랜잭션 상태를 돌려준다.
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
  }

  private Camera mockCamera(UUID cameraId, String name, Device device) {
    Camera camera = mock(Camera.class);
    when(camera.getId()).thenReturn(cameraId);
    when(camera.getName()).thenReturn(name);
    when(camera.getDevice()).thenReturn(device);
    return camera;
  }

  private Device mockDevice(UUID deviceId, Client client) {
    Device device = mock(Device.class);
    when(device.getId()).thenReturn(deviceId);
    when(device.getClient()).thenReturn(client);
    return device;
  }

  private Client mockClient(UUID clientId) {
    Client client = mock(Client.class);
    when(client.getId()).thenReturn(clientId);
    return client;
  }

  private void stubSaveEcho() {
    when(repository.save(any(AutoThresholdHistory.class)))
        .thenAnswer(inv -> inv.getArgument(0));
  }

  @Test
  @DisplayName("AUTO 일반 상승(0.1→0.15) — 이력 저장, 상한 미도달, Slack 미발송")
  void auto_normalRise_recordsWithoutSlack() {
    stubSaveEcho();
    UUID cameraId = UUID.randomUUID();
    UUID deviceId = UUID.randomUUID();
    UUID clientId = UUID.randomUUID();
    Camera camera = mockCamera(cameraId, "cam-a", mockDevice(deviceId, mockClient(clientId)));

    service.record(camera, 0.1, 0.15, ThresholdChangeSource.AUTO);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    AutoThresholdHistory h = captor.getValue();
    assertThat(h.getCameraId()).isEqualTo(cameraId);
    assertThat(h.getDeviceId()).isEqualTo(deviceId);
    assertThat(h.getClientId()).isEqualTo(clientId);
    assertThat(h.getCameraName()).isEqualTo("cam-a");
    assertThat(h.getBeforeThreshold()).isEqualTo(0.1);
    assertThat(h.getAfterThreshold()).isEqualTo(0.15);
    assertThat(h.getChangeSource()).isEqualTo(ThresholdChangeSource.AUTO);
    assertThat(h.getReachedMax()).isFalse();
    assertThat(h.getAdjustedAt()).isNotNull();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("AUTO 상한 도달 상승(0.97→1.0) — 이력 저장(reachedMax=true) + Slack 1회 발송")
  void auto_riseToMax_sendsSlack() {
    stubSaveEcho();
    Camera camera = mockCamera(UUID.randomUUID(), "cam-b",
        mockDevice(UUID.randomUUID(), mockClient(UUID.randomUUID())));

    service.record(camera, 0.97, 1.0, ThresholdChangeSource.AUTO);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getReachedMax()).isTrue();
    verify(slackService, times(1)).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("AUTO 이미 상한(1.0→1.0, clamp) — 이력은 남기되 상승이 아니므로 Slack 미발송")
  void auto_alreadyAtMax_recordsButNoSlack() {
    stubSaveEcho();
    Camera camera = mockCamera(UUID.randomUUID(), "cam-c",
        mockDevice(UUID.randomUUID(), mockClient(UUID.randomUUID())));

    service.record(camera, 1.0, 1.0, ThresholdChangeSource.AUTO);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getReachedMax()).isTrue();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("MANUAL 상한 도달(0.5→1.0) — 이력 저장(MANUAL), Slack 미발송(수동은 알람 안 함)")
  void manual_reachMax_noSlack() {
    stubSaveEcho();
    Camera camera = mockCamera(UUID.randomUUID(), "cam-d",
        mockDevice(UUID.randomUUID(), mockClient(UUID.randomUUID())));

    service.record(camera, 0.5, 1.0, ThresholdChangeSource.MANUAL);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getChangeSource()).isEqualTo(ThresholdChangeSource.MANUAL);
    assertThat(captor.getValue().getReachedMax()).isTrue();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("카메라 연결 없음(device=null) — deviceId/clientId 는 NULL 로 저장")
  void nullDevice_storesNullIds() {
    stubSaveEcho();
    UUID cameraId = UUID.randomUUID();
    Camera camera = mockCamera(cameraId, "cam-e", null);

    service.record(camera, 0.1, 0.15, ThresholdChangeSource.AUTO);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    AutoThresholdHistory h = captor.getValue();
    assertThat(h.getCameraId()).isEqualTo(cameraId);
    assertThat(h.getDeviceId()).isNull();
    assertThat(h.getClientId()).isNull();
  }

  @Test
  @DisplayName("device 는 있으나 client=null — clientId 만 NULL")
  void nullClient_storesNullClientId() {
    stubSaveEcho();
    UUID deviceId = UUID.randomUUID();
    Camera camera = mockCamera(UUID.randomUUID(), "cam-f", mockDevice(deviceId, null));

    service.record(camera, 0.1, 0.15, ThresholdChangeSource.AUTO);

    ArgumentCaptor<AutoThresholdHistory> captor = ArgumentCaptor.forClass(AutoThresholdHistory.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getDeviceId()).isEqualTo(deviceId);
    assertThat(captor.getValue().getClientId()).isNull();
  }

  @Test
  @DisplayName("저장 실패 시 예외를 전파하지 않고 null 반환 (호출측 흐름 보호)")
  void saveFailure_isSwallowed() {
    when(repository.save(any(AutoThresholdHistory.class))).thenThrow(new RuntimeException("db down"));
    Camera camera = mockCamera(UUID.randomUUID(), "cam-g",
        mockDevice(UUID.randomUUID(), mockClient(UUID.randomUUID())));

    AutoThresholdHistory result = service.record(camera, 0.97, 1.0, ThresholdChangeSource.AUTO);

    assertThat(result).isNull();
    verify(slackService, never()).sendMonitoringMessage(anyString());
  }

  @Test
  @DisplayName("필수 인자 누락(camera/after/source=null) — 저장 없이 null 반환")
  void nullArgs_skipRecord() {
    Camera camera = mockCamera(UUID.randomUUID(), "cam-h", null);

    assertThat(service.record(null, 0.1, 0.15, ThresholdChangeSource.AUTO)).isNull();
    assertThat(service.record(camera, 0.1, null, ThresholdChangeSource.AUTO)).isNull();
    assertThat(service.record(camera, 0.1, 0.15, null)).isNull();

    verify(repository, never()).save(any());
  }
}
