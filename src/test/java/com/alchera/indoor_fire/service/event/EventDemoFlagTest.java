package com.alchera.indoor_fire.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.EventRepository;

/**
 * FSIF-1482: 이벤트가 시연(데모) 중 발생한 것인지 구분하는 event.is_demo_mode 스냅샷 검증.
 *
 * 판정 기준은 클라이언트 AND 카메라 데모 모드이며, HITL 생성 경로(recordDemoMode=false)는
 * 대상에서 제외되어 항상 false 로 기록된다.
 */
class EventDemoFlagTest {

  private EventRepository eventRepository;
  private CameraRepository cameraRepository;
  private EventService service;

  @BeforeEach
  void setUp() {
    eventRepository = mock(EventRepository.class);
    cameraRepository = mock(CameraRepository.class);
    service = new EventService(eventRepository, null, null, cameraRepository);

    when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
    when(cameraRepository.save(any(Camera.class))).thenAnswer(inv -> inv.getArgument(0));
  }

  private UUID stubCamera(boolean clientDemo, boolean cameraDemo) {
    Client client = new Client();
    client.setIsDemoMode(clientDemo);
    client.setIsCommissioningMode(false);

    Device device = new Device();
    device.setClient(client);

    Camera camera = new Camera();
    camera.setDevice(device);
    camera.setIsDemoMode(cameraDemo);

    UUID cameraId = UUID.randomUUID();
    when(cameraRepository.findById(cameraId)).thenReturn(Optional.of(camera));
    return cameraId;
  }

  @Test
  @DisplayName("클라이언트·카메라 모두 데모 모드면 isDemoMode=true 로 기록한다")
  void bothDemoMarksEvent() throws Exception {
    Event event = service.createEvent(stubCamera(true, true), true);
    assertThat(event.getIsDemoMode()).isTrue();
  }

  @Test
  @DisplayName("한쪽만 데모 모드면 isDemoMode=false (AND 조건)")
  void partialDemoDoesNotMarkEvent() throws Exception {
    assertThat(service.createEvent(stubCamera(true, false), true).getIsDemoMode()).isFalse();
    assertThat(service.createEvent(stubCamera(false, true), true).getIsDemoMode()).isFalse();
    assertThat(service.createEvent(stubCamera(false, false), true).getIsDemoMode()).isFalse();
  }

  @Test
  @DisplayName("HITL 경로(recordDemoMode=false)는 데모 상태와 무관하게 항상 false")
  void hitlPathNeverMarksDemo() throws Exception {
    assertThat(service.createEvent(stubCamera(true, true), false).getIsDemoMode()).isFalse();
  }

  @Test
  @DisplayName("기존 단일 인자 createEvent 는 데모 플래그를 기록하지 않는다")
  void legacyOverloadDefaultsToFalse() throws Exception {
    assertThat(service.createEvent(stubCamera(true, true)).getIsDemoMode()).isFalse();
  }
}
