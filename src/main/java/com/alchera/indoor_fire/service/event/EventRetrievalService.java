package com.alchera.indoor_fire.service.event;

import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;

import com.alchera.indoor_fire.database.custom.CustomEventDto;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventAlertDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventDetailDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventDto;
import com.alchera.indoor_fire.dto.response.external.event.ResultEventDto;
import com.alchera.indoor_fire.service.event_check.UserEventCheckService;
import com.alchera.indoor_fire.service.image.ImageService;
import com.alchera.indoor_fire.service.s3.SpecificS3Service;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class EventRetrievalService {

  private final EventService eventService;
  private final UserEventCheckService userEventCheckService;
  private final SpecificS3Service specificS3Service;
  private final ImageService imageService;

  public EventRetrievalService(
      EventService eventService,
      UserEventCheckService userEventCheckService,
      SpecificS3Service specificS3Service,
      ImageService imageService) {
    this.eventService = eventService;
    this.userEventCheckService = userEventCheckService;
    this.specificS3Service = specificS3Service;
    this.imageService = imageService;
  }

  public ResponseGetEventDetailDto getEventDetail(UUID eventId, UUID clientId, UUID userId) throws FireScoutError {
    Event event = validateEventAccess(eventId, clientId);
    EventImageData imageData = getEventImageData(event);

    Boolean checkEvent = userEventCheckService.checkEvent(userId, eventId);

    return new ResponseGetEventDetailDto(
        event,
        checkEvent,
        imageData.getBase64Image(),
        imageData.getFileName());
  }

  public ResponseGetEventAlertDto getEventAlert(UUID eventId, UUID clientId, UUID userId) throws FireScoutError {
    Event event = validateEventAccess(eventId, clientId);
    EventImageData imageData = getEventImageData(event);

    log.info("userId, eventId: {}, {}", userId, eventId);

    return new ResponseGetEventAlertDto(
        event,
        imageData.getBase64Image(),
        imageData.getFileName());
  }

  public ResponseGetEventDto getEventList(UUID clientId, UUID userId, Integer page, Integer size)
      throws FireScoutError {
    Page<CustomEventDto> eventPage = eventService.getEventByClient(clientId, page, size, userId);
    log.info("event: {}", eventPage);

    ResponseGetEventDto response = new ResponseGetEventDto();
    List<ResultEventDto> result = new ArrayList<>();

    eventPage.forEach(e -> result.add(new ResultEventDto(e)));

    response.setEvent(result);
    response.setPage(eventPage.getNumber());
    response.setSize(eventPage.getSize());
    response.setTotalElements(Integer.parseInt(String.valueOf(eventPage.getTotalElements())));
    response.setTotalPages(eventPage.getTotalPages());

    return response;
  }

  private Event validateEventAccess(UUID eventId, UUID clientId) throws FireScoutError {
    Event event = eventService.getEventDetail(eventId);
    if (!event.getCamera().getDevice().getClient().getId().equals(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
    
    // isCommissioningMode가 true인 이벤트는 조회 불가
    if (event.getIsCommissioningMode()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
    
    return event;
  }

  private EventImageData getEventImageData(Event event) {
    Client client = event.getCamera().getDevice().getClient();
    Boolean exposureEventImage = client.getEventImage();
    UUID eventId = event.getId();

    String base64Image = null;
    String fileName = null;

    try {
      if (eventId != null) {
        byte[] image = specificS3Service.getEventImage(event);

        if (image != null && exposureEventImage) {
          String type = imageService.detectImageType(image);
          if (type != null) {
            fileName = eventId.toString() + "." + type;
            base64Image = Base64.getEncoder().encodeToString(image);
          } else {
            log.error("Failed to detect image type");
          }
        } else if (!exposureEventImage) {
          base64Image = "";
        } else {
          log.error("Failed to get image from S3");
        }
      } else {
        log.error("EventId is null");
      }
    } catch (Exception e) {
      log.error("Failed to process image: {}", e.getMessage());
    }

    return new EventImageData(base64Image, fileName);
  }

  private static class EventImageData {
    private final String base64Image;
    private final String fileName;

    public EventImageData(String base64Image, String fileName) {
      this.base64Image = base64Image;
      this.fileName = fileName;
    }

    public String getBase64Image() {
      return base64Image;
    }

    public String getFileName() {
      return fileName;
    }
  }
}