package com.alchera.indoor_fire.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Camera;

/**
 * FSIF-1469: 서버측 감지 게이트. 감지 토글 off 카메라는 sync gap 동안에도
 * 이벤트가 생성되지 않도록 shouldCreateEvent 이전에 차단된다.
 */
class EventCreationServiceGateTest {

  private Camera camera(Boolean inference) {
    Camera camera = new Camera();
    camera.setIsInference(inference);
    return camera;
  }

  @Test
  @DisplayName("감지 토글 off 면 게이트가 닫힌다(이벤트 미생성)")
  void gate_closedWhenOff() {
    assertThat(EventCreationService.isDetectionEnabled(camera(false))).isFalse();
  }

  @Test
  @DisplayName("감지 토글 on 이면 게이트가 열린다")
  void gate_openWhenOn() {
    assertThat(EventCreationService.isDetectionEnabled(camera(true))).isTrue();
  }

  @Test
  @DisplayName("토글 null 은 활성으로 간주(DEFAULT true 와 일관)")
  void gate_openWhenNull() {
    assertThat(EventCreationService.isDetectionEnabled(camera(null))).isTrue();
  }
}
