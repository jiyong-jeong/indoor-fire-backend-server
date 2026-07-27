package com.alchera.indoor_fire.service.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.service.camera.CameraService;

/**
 * FSIF-1468: 데모(시연) 모드에서 HITL 을 우회(bypass)해 데모 이벤트가 일반 알람 경로로 직행할 때,
 * 자동 임계값 조정(auto threshold adjustment)이 실제 카메라 임계값을 왜곡하지 않아야 한다.
 *
 * adjustThresholdIfEnabled(camera, isDemoMode) 의 분기를 리플렉션으로 직접 검증한다.
 * - 데모 이벤트: isAutoThresholdAdjustment 가 켜져 있어도 조정하지 않는다.
 * - 일반 이벤트: 기존대로 +0.1 조정한다.
 */
class DemoThresholdAdjustmentTest {

  private final CameraService cameraService = mock(CameraService.class);

  // cameraService 만 실제 mock 으로 주입하고 나머지 의존성은 사용하지 않으므로 null 로 생성한다.
  private final EventCreationService service =
      new EventCreationService(null, null, null, null, null, cameraService, null, null, null, null, null, null, null);

  private void invokeAdjust(Camera camera, boolean isDemoMode) throws Exception {
    Method method = EventCreationService.class.getDeclaredMethod(
        "adjustThresholdIfEnabled", Camera.class, boolean.class);
    method.setAccessible(true);
    method.invoke(service, camera, isDemoMode);
  }

  private Camera mockCamera(boolean autoAdjust, double threshold) {
    Camera camera = mock(Camera.class);
    when(camera.getId()).thenReturn(UUID.randomUUID());
    when(camera.getIsAutoThresholdAdjustment()).thenReturn(autoAdjust);
    when(camera.getEventThreshold()).thenReturn(threshold);
    return camera;
  }

  @Test
  @DisplayName("데모 이벤트는 자동 조정이 켜져 있어도 임계값을 변경하지 않는다")
  void demoEventSkipsThresholdAdjustment() throws Exception {
    Camera camera = mock(Camera.class);
    when(camera.getId()).thenReturn(UUID.randomUUID());

    invokeAdjust(camera, true);

    verify(cameraService, never()).updateCameraThreshold(camera.getId(), 0.2);
    verify(cameraService, never()).updateCameraThreshold(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyDouble());
  }

  @Test
  @DisplayName("일반 이벤트는 자동 조정이 켜져 있으면 임계값을 +0.1 올린다")
  void normalEventAdjustsThreshold() throws Exception {
    Camera camera = mockCamera(true, 0.1);

    invokeAdjust(camera, false);

    verify(cameraService).updateCameraThreshold(camera.getId(), 0.2);
  }

  @Test
  @DisplayName("일반 이벤트라도 자동 조정이 꺼져 있으면 임계값을 변경하지 않는다")
  void normalEventWithoutAutoAdjustDoesNothing() throws Exception {
    Camera camera = mockCamera(false, 0.1);

    invokeAdjust(camera, false);

    verify(cameraService, never()).updateCameraThreshold(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyDouble());
  }
}
