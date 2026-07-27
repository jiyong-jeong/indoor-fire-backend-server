package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Hitl;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.HitlRepository;
import com.alchera.indoor_fire.database.types.HitlStatus;
import com.alchera.indoor_fire.database.types.HitlType;

/**
 * 'AI 자동 탐지 / 이번 주 탐지' 총계(countByClientIdAndDetectedAtBetween)가
 * yolo+clip 통과분을 status 무관하게 세되, 데모(DEMO_MODE)·삭제된 카메라/장비·기간 밖 건은
 * 제외하는지 실제 Postgres 로 검증한다. (FSIF-1467)
 *
 * <p>파이프라인 2단계 분리로, 이 총계(hitl)는 event(고객 직접 조치)의 상위집합이다.
 */
class HitlWeeklyDetectionCountE2ETest extends BaseE2ETest {

  @Autowired private CameraRepository cameraRepository;
  @Autowired private HitlRepository hitlRepository;

  private static final LocalDateTime START = LocalDateTime.of(2026, 6, 30, 0, 0);
  private static final LocalDateTime END = LocalDateTime.of(2026, 7, 6, 23, 59, 59);
  private static final LocalDateTime IN_RANGE = LocalDateTime.of(2026, 7, 1, 10, 0);
  private static final LocalDateTime OUT_OF_RANGE = LocalDateTime.of(2026, 7, 20, 10, 0);

  private final List<Hitl> createdHitls = new ArrayList<>();
  private final List<Camera> createdCameras = new ArrayList<>();

  @AfterEach
  void cleanup() {
    hitlRepository.deleteAll(createdHitls);
    cameraRepository.deleteAll(createdCameras);
    createdHitls.clear();
    createdCameras.clear();
  }

  @Test
  @DisplayName("탐지 총계는 status 무관 전량을 세되 데모·삭제 카메라/장비·기간 밖은 제외한다")
  void weeklyDetectionCount_countsAllStatuses_excludesDemoAndDeleted() {
    Client client = createClient("hitl-week-count");
    Device liveDevice = createDevice(client, null);
    Device deletedDevice = createDevice(client, null);
    deletedDevice.setIsDeleted(true);
    deviceRepository.save(deletedDevice);

    Camera liveCam = createCamera(liveDevice, false);
    Camera deletedCam = createCamera(liveDevice, true);
    Camera camOnDeletedDevice = createCamera(deletedDevice, false);

    // 포함(2건): 살아있는 카메라·장비 + 기간 내 + 데모 아님 — status 는 무관
    createHitl(liveCam, IN_RANGE, HitlStatus.PENDING, HitlType.NORMAL);
    createHitl(liveCam, IN_RANGE, HitlStatus.CONFIRMED, HitlType.NORMAL);
    // 제외 대상들
    createHitl(liveCam, IN_RANGE, HitlStatus.CONFIRMED, HitlType.DEMO_MODE);   // 데모
    createHitl(liveCam, OUT_OF_RANGE, HitlStatus.PENDING, HitlType.NORMAL);    // 기간 밖
    createHitl(deletedCam, IN_RANGE, HitlStatus.PENDING, HitlType.NORMAL);     // 삭제 카메라
    createHitl(camOnDeletedDevice, IN_RANGE, HitlStatus.PENDING, HitlType.NORMAL); // 삭제 장비

    long total = hitlRepository.countByClientIdAndDetectedAtBetween(client.getId(), START, END);

    assertThat(total).isEqualTo(2);
  }

  private Camera createCamera(Device device, boolean deleted) {
    Camera camera = new Camera();
    camera.setDevice(device);
    camera.setStatus(true);
    camera.setName("e2e-cam-" + UUID.randomUUID().toString().substring(0, 8));
    camera.setDescription("e2e cam");
    camera.setIsActive(true);
    camera.setIsDeleted(deleted);
    camera.setCreatedAt(LocalDateTime.now());
    camera.setUpdatedAt(LocalDateTime.now());
    Camera saved = cameraRepository.save(camera);
    createdCameras.add(saved);
    return saved;
  }

  private void createHitl(Camera camera, LocalDateTime detectedAt, HitlStatus status, HitlType type) {
    Hitl hitl = new Hitl(camera, detectedAt, null);
    hitl.setStatus(status);
    hitl.setType(type);
    createdHitls.add(hitlRepository.save(hitl));
  }
}
