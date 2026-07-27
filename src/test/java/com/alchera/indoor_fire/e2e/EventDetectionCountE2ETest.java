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
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.EventRepository;

/**
 * 주간 리포트 탐지 수 총계(countByClientIdAndEventTimeBetween)가 event 기준으로 교체된 뒤에도
 * 삭제된 카메라/장비의 이벤트, 비가시(isVisible=false)·시운전(isCommissioningMode=true) 이벤트를
 * 제외하고, 카메라별 목록(findAllByClientForReport)과 집계 기준이 일치하는지 검증한다. (FSIF-1467)
 */
class EventDetectionCountE2ETest extends BaseE2ETest {

  @Autowired private CameraRepository cameraRepository;
  @Autowired private EventRepository eventRepository;

  private static final LocalDateTime START = LocalDateTime.of(2026, 6, 30, 0, 0);
  private static final LocalDateTime END = LocalDateTime.of(2026, 7, 6, 23, 59, 59);
  private static final LocalDateTime IN_RANGE = LocalDateTime.of(2026, 7, 1, 10, 0);
  private static final LocalDateTime OUT_OF_RANGE = LocalDateTime.of(2026, 7, 20, 10, 0);

  private final List<Event> createdEvents = new ArrayList<>();
  private final List<Camera> createdCameras = new ArrayList<>();

  @AfterEach
  void cleanup() {
    eventRepository.deleteAll(createdEvents);
    cameraRepository.deleteAll(createdCameras);
    createdEvents.clear();
    createdCameras.clear();
  }

  @Test
  @DisplayName("탐지 총계는 삭제 카메라/장비·비가시·시운전 이벤트를 제외한다")
  void weeklyDetectionCount_excludesDeletedAndInvisibleAndCommissioning() {
    Client client = createClient("event-count");
    Device liveDevice = createDevice(client, null);
    Device deletedDevice = createDevice(client, null);
    deletedDevice.setIsDeleted(true);
    deviceRepository.save(deletedDevice);

    Camera liveCam = createCamera(liveDevice, false);
    Camera deletedCam = createCamera(liveDevice, true);
    Camera camOnDeletedDevice = createCamera(deletedDevice, false);

    // 총계에 포함되어야 하는 유일한 건: 살아있는 카메라·장비 + 가시 + 시운전 아님 + 기간 내
    createEvent(liveCam, IN_RANGE, true, false);
    // 제외 대상들
    createEvent(liveCam, OUT_OF_RANGE, true, false);   // 기간 밖
    createEvent(liveCam, IN_RANGE, false, false);      // 비가시(isVisible=false)
    createEvent(liveCam, IN_RANGE, true, true);        // 시운전(isCommissioningMode=true)
    createEvent(deletedCam, IN_RANGE, true, false);    // 삭제된 카메라
    createEvent(camOnDeletedDevice, IN_RANGE, true, false); // 삭제된 장비

    long total = eventRepository.countByClientIdAndEventTimeBetween(client.getId(), START, END);

    long perCameraSum = cameraRepository.findAllByClientForReport(client).stream()
        .mapToLong(cam -> eventRepository.countAlarmsByCamera(cam.getId(), START, END))
        .sum();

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

  private void createEvent(Camera camera, LocalDateTime eventTime, boolean visible, boolean commissioning) {
    Event event = new Event();
    event.setCamera(camera);
    event.setDevice(camera.getDevice());
    event.setEventTime(eventTime);
    event.setIsVisible(visible);
    event.setIsCommissioningMode(commissioning);
    createdEvents.add(eventRepository.save(event));
  }
}
