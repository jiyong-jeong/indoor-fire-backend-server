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

/**
 * '이번 주 탐지' 총계(countByClientIdAndStatusAndDetectedAtBetween)가 삭제된 카메라/장비의
 * 탐지를 제외하는지 검증한다. (FSIF-1448)
 *
 * 총계와 카메라별 목록(findAllByClientForReport, isDeleted=false)의 집계 기준이 달라
 * 상단 '탐지 N건'과 하단 '탐지 카메라 0'이 어긋나던 문제를 바로잡은 변경.
 */
class HitlDetectionCountE2ETest extends BaseE2ETest {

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
  @DisplayName("이번 주 탐지 총계는 삭제된 카메라/장비의 확정 탐지를 제외한다")
  void weeklyDetectionCount_excludesDeletedCameraAndDevice() {
    Client client = createClient("hitl-count");
    Device liveDevice = createDevice(client, null);
    Device deletedDevice = createDevice(client, null);
    deletedDevice.setIsDeleted(true);
    deviceRepository.save(deletedDevice);

    Camera liveCam = createCamera(liveDevice, false);
    Camera deletedCam = createCamera(liveDevice, true);
    Camera camOnDeletedDevice = createCamera(deletedDevice, false);

    // 총계에 포함되어야 하는 유일한 건: 살아있는 카메라·장비 + CONFIRMED + 기간 내
    createHitl(liveCam, IN_RANGE, HitlStatus.CONFIRMED);
    // 제외 대상들
    createHitl(liveCam, IN_RANGE, HitlStatus.PENDING);          // 미확정(status)
    createHitl(liveCam, OUT_OF_RANGE, HitlStatus.CONFIRMED);    // 기간 밖
    createHitl(deletedCam, IN_RANGE, HitlStatus.CONFIRMED);     // 삭제된 카메라
    createHitl(camOnDeletedDevice, IN_RANGE, HitlStatus.CONFIRMED); // 삭제된 장비

    // ① 상단 '이번 주 탐지' 총계
    long total = hitlRepository.countByClientIdAndStatusAndDetectedAtBetween(
        client.getId(), HitlStatus.CONFIRMED, START, END);

    // ② 하단 '카메라별 목록'이 쓰는 실제 경로로 합계 산출
    //    (getCameraReports → findAllByClientForReport + 카메라별 count 와 동일)
    long perCameraSum = cameraRepository.findAllByClientForReport(client).stream()
        .mapToLong(cam -> hitlRepository.countByCameraIdAndStatusAndDetectedAtBetween(
            cam.getId(), HitlStatus.CONFIRMED, START, END))
        .sum();

    // 삭제 카메라/장비 탐지가 있어도 총계와 카메라별 합계가 일치해야 한다(정합성).
    assertThat(total).isEqualTo(1);
    assertThat(total).isEqualTo(perCameraSum);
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

  private void createHitl(Camera camera, LocalDateTime detectedAt, HitlStatus status) {
    Hitl hitl = new Hitl(camera, detectedAt, null);
    hitl.setStatus(status);
    createdHitls.add(hitlRepository.save(hitl));
  }
}
