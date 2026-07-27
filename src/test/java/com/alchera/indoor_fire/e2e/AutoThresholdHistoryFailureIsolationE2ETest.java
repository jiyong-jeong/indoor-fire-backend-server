package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.AutoThresholdHistoryRepository;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.slack.SlackService;

/**
 * FSIF-1478: 이력 저장 실패가 threshold 변경(호출측) 흐름을 오염시키지 않는지 '실제 프록시/트랜잭션'
 * 위에서 검증한다.
 *
 * 이력 저장은 {@code REQUIRES_NEW} 독립 트랜잭션에서 수행되므로, 저장이 실패해도
 * (1) 호출측으로 예외가 전파되지 않고 (UnexpectedRollbackException 포함),
 * (2) 이미 커밋된 카메라 threshold 변경은 그대로 유지된다.
 *
 * plain mock 단위 테스트는 프록시가 없어 rollback-only 전파를 재현하지 못하므로, 이 격리는
 * 반드시 통합 테스트로 확인한다.
 */
class AutoThresholdHistoryFailureIsolationE2ETest extends BaseE2ETest {

  @Autowired private CameraRepository cameraRepository;
  @Autowired private CameraService cameraService;

  // 이력 저장을 강제로 실패시켜, 그 실패가 카메라 변경 흐름을 막지 않는지 확인한다.
  @MockBean private AutoThresholdHistoryRepository thresholdHistoryRepository;
  @MockBean private SlackService slackService;

  private Camera camera;

  @BeforeEach
  void seedFixture() {
    when(thresholdHistoryRepository.save(any())).thenThrow(new RuntimeException("history db down"));
    Client client = createClient("thr-iso");
    Device device = createDevice(client, "e2e-thr-iso-" + UUID.randomUUID().toString().substring(0, 8));
    Camera c = new Camera();
    c.setDevice(device);
    c.setStatus(true);
    c.setName("e2e-cam-iso-" + UUID.randomUUID().toString().substring(0, 8));
    c.setDescription("e2e threshold isolation camera");
    c.setEventThreshold(0.1);
    c.setIsAutoThresholdAdjustment(true);
    camera = cameraRepository.save(c);
  }

  @Test
  @DisplayName("MANUAL: 이력 저장 실패해도 updateCamera 는 500 없이 카메라 threshold 변경을 커밋한다")
  void manualUpdate_historyInsertFailure_stillCommitsCameraChange() {
    assertThatCode(() -> cameraService.updateCamera(
        camera.getId(), null, null, null, null, null, null, null,
        0.5, null, null, null, null))
        .doesNotThrowAnyException();

    Camera reloaded = cameraRepository.findById(camera.getId()).orElseThrow();
    assertThat(reloaded.getEventThreshold()).isEqualTo(0.5);
  }

  @Test
  @DisplayName("AUTO: 이력 저장 실패해도 updateCameraThreshold 는 예외 없이 threshold 변경을 커밋한다")
  void autoAdjust_historyInsertFailure_stillCommitsCameraChange() {
    assertThatCode(() -> cameraService.updateCameraThreshold(camera.getId(), 0.15))
        .doesNotThrowAnyException();

    Camera reloaded = cameraRepository.findById(camera.getId()).orElseThrow();
    assertThat(reloaded.getEventThreshold()).isEqualTo(0.15);
  }
}
