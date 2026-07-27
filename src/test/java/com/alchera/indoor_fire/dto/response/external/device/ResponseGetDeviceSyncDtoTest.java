package com.alchera.indoor_fire.dto.response.external.device;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.config.DemoModeConfig;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.StreamingInfo;

/**
 * FSIF-1469: 카메라별 화재/연기 감지 토글(통합 운용)이 AI Box 동기화 응답에 반영되는지 검증.
 * 감지 토글이 off 인 카메라는 동기화 대상(cameras)에서 서버측으로 제외(필터링)된다.
 */
class ResponseGetDeviceSyncDtoTest {

  private Camera camera(UUID id, Boolean inference) {
    Camera camera = new Camera();
    camera.setId(id);
    StreamingInfo streaming = new StreamingInfo();
    streaming.setUrl("rtsp://192.0.2.1:8554/stream");
    camera.setStreamingInfo(streaming);
    camera.setIsInference(inference);
    return camera;
  }

  private Camera demoCamera(UUID id, Boolean inference) {
    Camera camera = camera(id, inference);
    camera.setIsDemoMode(true);
    return camera;
  }

  @Test
  @DisplayName("감지 토글 off 카메라는 동기화 대상에서 제외된다")
  void sync_excludesOffCamera() {
    Camera off = camera(UUID.randomUUID(), false);

    ResponseGetDeviceSyncDto dto = ResponseGetDeviceSyncDto.fromDevice(new Device(), List.of(off));

    assertThat(dto.getCameras()).isEmpty();
  }

  @Test
  @DisplayName("감지 토글 on 카메라는 포함되고 is_inference 가 true 로 내려간다")
  void sync_includesOnCamera() {
    UUID id = UUID.randomUUID();
    Camera on = camera(id, true);

    ResponseGetDeviceSyncDto dto = ResponseGetDeviceSyncDto.fromDevice(new Device(), List.of(on));

    Map<String, String> config = dto.getCameras().get(0);
    assertThat(config).containsEntry("uuid", id.toString());
    assertThat(config).containsEntry("is_inference", "true");
  }

  @Test
  @DisplayName("토글 값이 null 이면 활성으로 간주해 포함된다")
  void sync_nullToggleDefaultsToTrue() {
    UUID id = UUID.randomUUID();
    Camera camera = camera(id, null);

    ResponseGetDeviceSyncDto dto = ResponseGetDeviceSyncDto.fromDevice(new Device(), List.of(camera));

    assertThat(dto.getCameras()).hasSize(1);
    assertThat(dto.getCameras().get(0)).containsEntry("is_inference", "true");
  }

  @Test
  @DisplayName("혼합 목록에서 off 카메라만 제외되고 on 카메라만 남는다")
  void sync_mixedList_keepsOnlyOnCameras() {
    UUID onId = UUID.randomUUID();
    Camera on = camera(onId, true);
    Camera off = camera(UUID.randomUUID(), false);

    ResponseGetDeviceSyncDto dto = ResponseGetDeviceSyncDto.fromDevice(new Device(), List.of(on, off));

    assertThat(dto.getCameras()).hasSize(1);
    assertThat(dto.getCameras().get(0)).containsEntry("uuid", onId.toString());
  }

  @Test
  @DisplayName("데모 동기화도 off 카메라를 제외한다")
  void syncDemo_excludesOffCamera() {
    UUID onId = UUID.randomUUID();
    Camera on = demoCamera(onId, true);
    Camera off = demoCamera(UUID.randomUUID(), false);

    ResponseGetDeviceSyncDto dto = ResponseGetDeviceSyncDto.fromDeviceForDemo(
        new Device(), List.of(on, off), new DemoModeConfig());

    assertThat(dto.getCameras()).hasSize(1);
    assertThat(dto.getCameras().get(0)).containsEntry("uuid", onId.toString());
  }
}
