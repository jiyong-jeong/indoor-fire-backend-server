package com.alchera.indoor_fire.controller.external.client;

import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.client.RequestGetClientCheckDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.client.ResponseGetClientCheckDto;
import com.alchera.indoor_fire.dto.response.external.client.ResponseGetClientDto;
import com.alchera.indoor_fire.service.client.ClientService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@Slf4j
public class ClientController {
  private final ClientService clientService;

  public ClientController(ClientService clientService) {
    this.clientService = clientService;
  }

  @GetMapping("/clients/check")
  public ResponseGetClientCheckDto getClientExistCheck(@Valid @ParameterObject RequestGetClientCheckDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("get Client error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    String name = dto.getName();

    Boolean check = clientService.checkClient(name);

    ResponseGetClientCheckDto response = new ResponseGetClientCheckDto();
    response.setIsExist(check);
    return response;
  }

  @GetMapping("/clients")
  public ResponseGetClientDto getClient(HttpServletRequest request) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (clientId == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Client client = clientService.getClient(clientId);

    ResponseGetClientDto response = new ResponseGetClientDto(client);
    return response;
  }

}
