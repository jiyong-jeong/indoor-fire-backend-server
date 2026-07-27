package com.alchera.indoor_fire.controller.internal.event;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.validation.BindingResult;

import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateHitlEventDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.event.ResponseCreateEventDto;
import com.alchera.indoor_fire.service.event.EventCreationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
public class AdminEventController {

  private final EventCreationService eventCreationService;

  public AdminEventController(EventCreationService eventCreationService) {
    this.eventCreationService = eventCreationService;
  }

  @PostMapping(value = "/internal/events/hitl", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseCreateEventDto createHitlEvent(
      HttpServletRequest request,
      @Valid @RequestPart("eventInfo") RequestCreateHitlEventDto dto,
      @RequestPart(value = "image", required = true) MultipartFile image,
      BindingResult bindingResult) throws FireScoutError {

    log.warn("[HITL_EVENT] Request received - hitlId={}, sendNotification={}, imageSize={}bytes",
        dto.getHitlId(), dto.getSendNotification(), image != null ? image.getSize() : 0);
    if (bindingResult.hasErrors()) {
      log.warn("[HITL_EVENT] Validation failed - errors={}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    return eventCreationService.createHitlEvent(dto, image);
  }
}