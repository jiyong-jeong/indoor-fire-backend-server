package com.alchera.indoor_fire.service.event;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.custom.CustomEventDto;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.EventRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EventService {
  private final EventRepository eventRepository;

  private final DeviceRepository deviceRepository;

  private final ClientRepository clientRepository;

  private final CameraRepository cameraRepository;

  @Value("${spring.application.event.interval.sec}")
  private String eventIntervalSec;

  public EventService(
      EventRepository eventRepository,
      DeviceRepository deviceRepository,
      ClientRepository clientRepository,
      CameraRepository cameraRepository) {
    this.eventRepository = eventRepository;
    this.deviceRepository = deviceRepository;
    this.clientRepository = clientRepository;
    this.cameraRepository = cameraRepository;
  }

  @Transactional
  public Event createEvent(
      UUID cameraId) throws FireScoutError {
    return createEvent(cameraId, false);
  }

  /**
   * @param recordDemoMode 데모 모드 여부를 이벤트에 스냅샷으로 기록할지. HITL 생성 경로는 false. (FSIF-1482)
   */
  @Transactional
  public Event createEvent(
      UUID cameraId, boolean recordDemoMode) throws FireScoutError {

    Camera camera = cameraRepository.findById(cameraId).orElse(null);

    if (camera == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Device device = camera.getDevice();
    if (device == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Event lastCreatedEvent = eventRepository.findTopByCameraOrderByEventTimeDesc(camera);
    LocalDateTime lastEventTime = lastCreatedEvent != null ? lastCreatedEvent.getEventTime() : null;

    LocalDateTime now = LocalDateTime.now();

    if (lastEventTime != null) {
      long interval = ChronoUnit.SECONDS.between(lastEventTime, now);
      if (interval < Integer.parseInt(eventIntervalSec))
        throw new FireScoutError(BaseResponseEnumCode.CODE_13);
    }

    Event event = new Event();

    event.setDevice(device);
    event.setCamera(camera);
    event.setEventTime(now);

    // 클라이언트의 isCommissioningMode 적용
    Client client = device.getClient();
    event.setIsCommissioningMode(client.getIsCommissioningMode());

    // 데모(시연) 여부는 클라이언트와 카메라가 모두 데모 모드일 때만 true (FSIF-1482)
    event.setIsDemoMode(recordDemoMode && isDemoMode(client, camera));

    Event createdEvent = eventRepository.save(event);

    camera.setRecentEvent(createdEvent);

    cameraRepository.save(camera);

    return createdEvent;
  }

  private boolean isDemoMode(Client client, Camera camera) {
    return Boolean.TRUE.equals(client.getIsDemoMode()) && Boolean.TRUE.equals(camera.getIsDemoMode());
  }

  public Event getEventDetail(UUID eventId) throws FireScoutError {
    Event event = eventRepository.findById(eventId).orElse(null);

    if (event == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    // isVisible이 false인 이벤트는 조회할 수 없음
    if (!event.getIsVisible()) {
      log.warn("Attempted to access hidden event: {}", eventId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return event;
  }

  public Page<CustomEventDto> getEventByDevice(UUID deviceId, int page, int size, UUID userId) throws FireScoutError {
    Device device = deviceRepository.findByIdAndIsActiveIsTrue(deviceId);

    if (device == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Pageable pageable = PageRequest.of(page, size, Sort.by("eventTime").descending());

    return eventRepository.findEventsByDeviceWithCheckStatus(device, userId, pageable);
  }

  public Page<CustomEventDto> getEventByClient(UUID clientId, int page, int size, UUID userId) throws FireScoutError {
    Client client = clientRepository.findByIdAndIsActiveIsTrue(clientId);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Pageable pageable = PageRequest.of(page, size, Sort.by("eventTime").descending());

    return eventRepository.findEventsByClientWithCheckStatus(client, userId, pageable);
  }

  public Event updateEvent(Event event) throws FireScoutError {
    if (event == null || event.getId() == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
    return eventRepository.save(event);
  }
}
