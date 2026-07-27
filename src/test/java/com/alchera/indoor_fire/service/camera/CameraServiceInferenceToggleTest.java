package com.alchera.indoor_fire.service.camera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.service.threshold.AutoThresholdHistoryService;

/**
 * FSIF-1469: 카메라 감지 토글(isInference) 의 생성/수정 저장·기본값·부분수정 동작 검증.
 */
@ExtendWith(MockitoExtension.class)
class CameraServiceInferenceToggleTest {

  @Mock private CameraRepository cameraRepository;
  @Mock private DeviceRepository deviceRepository;
  @Mock private ClientRepository clientRepository;
  @Mock private CameraConfigMemoryService cameraConfigMemoryService;
  @Mock private AutoThresholdHistoryService autoThresholdHistoryService;

  @InjectMocks private CameraService cameraService;

  private void stubDevice(UUID deviceId) {
    Device device = new Device();
    device.setId(deviceId);
    when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
  }

  private void stubDevice(UUID deviceId, Float fireThreshold) {
    Device device = new Device();
    device.setId(deviceId);
    device.setFireThreshold(fireThreshold);
    when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
  }

  private void stubSaveEcho() {
    when(cameraRepository.save(any(Camera.class))).thenAnswer(inv -> inv.getArgument(0));
  }

  @Test
  @DisplayName("createCamera — isInference 미지정(null)이면 기본 true 로 저장")
  void create_defaultsToTrue() throws FireScoutError {
    UUID deviceId = UUID.randomUUID();
    stubDevice(deviceId);
    stubSaveEcho();

    Camera created = cameraService.createCamera(
        deviceId, true, "cam", null, null, null, null, null, null, null, null);

    assertThat(created.getIsInference()).isTrue();
  }

  @Test
  @DisplayName("createCamera — isInference=false 를 명시하면 그대로 저장")
  void create_explicitFalse() throws FireScoutError {
    UUID deviceId = UUID.randomUUID();
    stubDevice(deviceId);
    stubSaveEcho();

    Camera created = cameraService.createCamera(
        deviceId, true, "cam", null, null, null, null, null, null, null, false);

    assertThat(created.getIsInference()).isFalse();
  }

  @Test
  @DisplayName("createCamera — event_threshold 기본값은 device.fire_threshold 를 따른다")
  void create_eventThresholdFromDeviceFireThreshold() throws FireScoutError {
    UUID deviceId = UUID.randomUUID();
    stubDevice(deviceId, 0.25f);
    stubSaveEcho();

    Camera created = cameraService.createCamera(
        deviceId, true, "cam", null, null, null, null, null, null, null, null);

    assertThat(created.getEventThreshold()).isEqualTo(0.25);
  }

  @Test
  @DisplayName("createCamera — device.fire_threshold 가 null 이면 기존 기본값(0.1) 유지")
  void create_eventThresholdFallsBackWhenFireThresholdNull() throws FireScoutError {
    UUID deviceId = UUID.randomUUID();
    stubDevice(deviceId, null);
    stubSaveEcho();

    Camera created = cameraService.createCamera(
        deviceId, true, "cam", null, null, null, null, null, null, null, null);

    assertThat(created.getEventThreshold()).isEqualTo(0.1);
  }

  @Test
  @DisplayName("updateCamera — isInference=false 지정 시 반영")
  void update_setsFalse() throws FireScoutError {
    UUID cameraId = UUID.randomUUID();
    Camera existing = new Camera();
    existing.setId(cameraId);
    existing.setIsInference(true);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(existing));
    stubSaveEcho();

    Camera updated = cameraService.updateCamera(
        cameraId, null, null, null, null, null, null, null, null, null, null, null, false);

    assertThat(updated.getIsInference()).isFalse();
  }

  @Test
  @DisplayName("updateCamera — isInference=null(부분수정)이면 기존 값 유지")
  void update_nullKeepsExisting() throws FireScoutError {
    UUID cameraId = UUID.randomUUID();
    Camera existing = new Camera();
    existing.setId(cameraId);
    existing.setIsInference(false);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(existing));
    stubSaveEcho();

    Camera updated = cameraService.updateCamera(
        cameraId, null, "renamed", null, null, null, null, null, null, null, null, null, null);

    assertThat(updated.getIsInference()).isFalse();
    assertThat(updated.getName()).isEqualTo("renamed");
  }

  @Test
  @DisplayName("deactivateSingleCamera — 감지 토글 off 카메라는 stale 자동 비활성화에서 제외")
  void deactivate_skipsInferenceOffCamera() {
    UUID cameraId = UUID.randomUUID();
    Camera off = new Camera();
    off.setId(cameraId);
    off.setStatus(true);
    off.setIsInference(false);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(off));

    cameraService.deactivateSingleCamera(cameraId);

    assertThat(off.getStatus()).isTrue();
    verify(cameraRepository, never()).save(any(Camera.class));
    verify(cameraConfigMemoryService).removeCameraProcessedTime(cameraId);
  }

  @Test
  @DisplayName("deactivateSingleCamera — 감지 토글 on 카메라는 정상 비활성화")
  void deactivate_deactivatesInferenceOnCamera() {
    UUID cameraId = UUID.randomUUID();
    Camera on = new Camera();
    on.setId(cameraId);
    on.setStatus(true);
    on.setIsInference(true);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(on));
    stubSaveEcho();

    cameraService.deactivateSingleCamera(cameraId);

    assertThat(on.getStatus()).isFalse();
    verify(cameraRepository).save(on);
  }

  @Test
  @DisplayName("updateCamera — 토글을 off 로 바꾸면 메모리 캐시에서 제거(배치 stale 오분류 원천 차단)")
  void update_toFalse_removesFromMemoryCache() throws FireScoutError {
    UUID cameraId = UUID.randomUUID();
    Camera existing = new Camera();
    existing.setId(cameraId);
    existing.setIsInference(true);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(existing));
    stubSaveEcho();

    cameraService.updateCamera(
        cameraId, null, null, null, null, null, null, null, null, null, null, null, false);

    verify(cameraConfigMemoryService).removeCameraProcessedTime(cameraId);
  }

  @Test
  @DisplayName("updateCamera — 토글 on/미지정(null)이면 캐시에서 제거하지 않음")
  void update_toTrueOrNull_keepsMemoryCache() throws FireScoutError {
    UUID cameraId = UUID.randomUUID();
    Camera existing = new Camera();
    existing.setId(cameraId);
    existing.setIsInference(false);
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(existing));
    stubSaveEcho();

    cameraService.updateCamera(
        cameraId, null, null, null, null, null, null, null, null, null, null, null, true);
    cameraService.updateCamera(
        cameraId, null, "renamed", null, null, null, null, null, null, null, null, null, null);

    verify(cameraConfigMemoryService, never()).removeCameraProcessedTime(any(UUID.class));
  }
}
