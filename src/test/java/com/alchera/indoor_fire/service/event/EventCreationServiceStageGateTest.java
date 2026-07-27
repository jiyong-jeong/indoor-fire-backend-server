package com.alchera.indoor_fire.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateEventDto;
import com.alchera.indoor_fire.dto.response.external.inferenece.InferenceResponse;
import com.alchera.indoor_fire.test.data.EventTestData;

/**
 * FSIF-1467: 감지 파이프라인 2단계 분리 검증.
 * <ul>
 *   <li>1단계 passedYoloClip (→ hitl): 외부 YOLO 통과분 중 CLIP(fire_detected) 까지 통과.</li>
 *   <li>2단계 passedEventThreshold (→ event): 카메라 event_threshold 통과.</li>
 * </ul>
 * 두 게이트의 AND 가 기존 단일 게이트와 동치이며, 1단계만 통과(2단계 미통과)한 건이 존재할 수 있어
 * hitl(탐지) >= event(고객 직접 조치) 가 성립함을 확인한다.
 */
class EventCreationServiceStageGateTest {

  // 두 판정 메서드는 주입 서비스들을 쓰지 않으므로 전부 null 로 생성한다.
  private final EventCreationService service =
      new EventCreationService(null, null, null, null, null, null, null, null, null, null, null, null, null);

  private boolean passedYoloClip(Camera camera, RequestCreateEventDto dto, InferenceResponse resp) throws Exception {
    Method m = EventCreationService.class.getDeclaredMethod(
        "passedYoloClip", Camera.class, RequestCreateEventDto.class, InferenceResponse.class);
    m.setAccessible(true);
    return (boolean) m.invoke(service, camera, dto, resp);
  }

  private boolean passedEventThreshold(RequestCreateEventDto dto, InferenceLog log, Double threshold) throws Exception {
    Method m = EventCreationService.class.getDeclaredMethod(
        "passedEventThreshold", RequestCreateEventDto.class, InferenceLog.class, Double.class);
    m.setAccessible(true);
    return (boolean) m.invoke(service, dto, log, threshold);
  }

  private Camera camera(Boolean inferenceEnabled) {
    Camera c = new Camera();
    c.setIsInference(inferenceEnabled);
    return c;
  }

  private InferenceResponse inference(boolean fireDetected) throws Exception {
    InferenceResponse r = new InferenceResponse();
    InferenceResponse.Data data = new InferenceResponse.Data();
    Field f = InferenceResponse.Data.class.getDeclaredField("fireDetected");
    f.setAccessible(true);
    f.setBoolean(data, fireDetected);
    r.setData(data);
    return r;
  }

  private InferenceLog inferenceLog(double fireConf, double smokeConf) {
    InferenceLog l = new InferenceLog();
    l.setFireConfidenceAiBox((float) fireConf);
    l.setSmokeConfidenceAiBox((float) smokeConf);
    return l;
  }

  @Test
  @DisplayName("1단계: fire_detected=true 면 yolo+clip 통과(hitl 대상)")
  void yoloClip_passWhenFireDetected() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    assertThat(passedYoloClip(camera(true), dto, inference(true))).isTrue();
  }

  @Test
  @DisplayName("1단계: fire_detected=false 면 미통과(hitl 미기록)")
  void yoloClip_failWhenNotFireDetected() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    assertThat(passedYoloClip(camera(true), dto, inference(false))).isFalse();
  }

  @Test
  @DisplayName("1단계: 감지 토글 off 면 fire_detected 여도 미통과(서버 최종 차단, FSIF-1469)")
  void yoloClip_failWhenDetectionDisabled() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    assertThat(passedYoloClip(camera(false), dto, inference(true))).isFalse();
  }

  @Test
  @DisplayName("1단계: byPassInference=true 면 무조건 통과")
  void yoloClip_passWhenBypass() throws Exception {
    RequestCreateEventDto dto = EventTestData.createByPassInferenceDto();
    assertThat(passedYoloClip(camera(true), dto, inference(false))).isTrue();
  }

  @Test
  @DisplayName("2단계: ai_box confidence 가 event_threshold 이상이면 통과(event 승격)")
  void eventThreshold_passWhenAboveThreshold() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    assertThat(passedEventThreshold(dto, inferenceLog(0.89, 0.75), 0.1)).isTrue();
  }

  @Test
  @DisplayName("2단계: confidence 가 event_threshold 미만이면 미통과 → hitl 만 남고 event 미생성")
  void eventThreshold_failWhenBelowThreshold() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    assertThat(passedEventThreshold(dto, inferenceLog(0.05, 0.05), 0.1)).isFalse();
  }

  @Test
  @DisplayName("hitl >= event: yolo+clip 통과했으나 threshold 미달이면 1단계 true·2단계 false 로 hitl 만 남는다")
  void hitlWithoutEvent_whenBelowThreshold() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    boolean stage1 = passedYoloClip(camera(true), dto, inference(true));
    boolean stage2 = passedEventThreshold(dto, inferenceLog(0.05, 0.05), 0.1);

    assertThat(stage1).isTrue();
    assertThat(stage2).isFalse();
  }
}
