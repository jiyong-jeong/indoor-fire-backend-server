package com.alchera.indoor_fire.controller.external.event;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.validation.BindingResult;
import org.springdoc.core.annotations.ParameterObject;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateEventDto;
import com.alchera.indoor_fire.dto.request.external.event.RequestGetEventDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.event.ResponseCreateEventByCameraDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseCreateEventDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventAlertDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventDetailDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseGetEventDto;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.event.EventCreationService;
import com.alchera.indoor_fire.service.event.EventRetrievalService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

@RestController
@Slf4j
public class EventController {

  private final EventCreationService eventCreationService;
  private final EventRetrievalService eventRetrievalService;
  private final CameraService cameraService;

  public EventController(
      EventCreationService eventCreationService,
      EventRetrievalService eventRetrievalService,
      CameraService cameraService) {
    this.eventCreationService = eventCreationService;
    this.eventRetrievalService = eventRetrievalService;
    this.cameraService = cameraService;
  }

  @PostMapping(value = "/events", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseCreateEventDto createEvent(
      HttpServletRequest request,
      @Valid @RequestPart("eventInfo") RequestCreateEventDto dto,
      @RequestPart(value = "image", required = true) MultipartFile image,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Camera camera = cameraService.getCameraDetail(dto.getCameraId());

    if (camera == null || camera.getDevice() == null || camera.getDevice().getClient() == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID requestedClientId = camera.getDevice().getClient().getId();
    UUID clientId = UUID.fromString((String) request.getAttribute("clientId"));
    if (!requestedClientId.equals(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    return eventCreationService.createEvent(dto, image);
  }

  @PostMapping("/events/cameras/{id}")
  public ResponseCreateEventByCameraDto createEventByCamera(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    return eventCreationService.createEventByCamera(id);
  }

  @GetMapping("/events/{id}")
  public ResponseGetEventDetailDto getEvent(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString((String) request.getAttribute("clientId"));
    UUID userId = UUID.fromString((String) request.getAttribute("userId"));

    return eventRetrievalService.getEventDetail(id, clientId, userId);
  }

  @GetMapping("/events/alert/{id}")
  public ResponseGetEventAlertDto getEventAlert(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString((String) request.getAttribute("clientId"));
    UUID userId = UUID.fromString((String) request.getAttribute("userId"));

    return eventRetrievalService.getEventAlert(id, clientId, userId);
  }

  @GetMapping("/events")
  public ResponseGetEventDto getEventList(
      HttpServletRequest request,
      @Valid @ParameterObject RequestGetEventDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("get Event error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    UUID userId = UUID.fromString(request.getAttribute("userId").toString());

    return eventRetrievalService.getEventList(clientId, userId, dto.getPage(), dto.getSize());
  }
}