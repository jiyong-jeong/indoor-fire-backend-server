package com.alchera.indoor_fire.controller.internal.client;

import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.client.RequestCreateAdminClientDto;
import com.alchera.indoor_fire.dto.request.internal.client.RequestDeleteAdminClientListDto;
import com.alchera.indoor_fire.dto.request.internal.client.RequestGetAdminClientListDto;
import com.alchera.indoor_fire.dto.request.internal.client.RequestGetClientAddressCheckDto;
import com.alchera.indoor_fire.dto.request.internal.client.RequestUpdateAdminClientDto;
import com.alchera.indoor_fire.dto.request.internal.client.RequestUpdateClientDemoModeDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseCreateAdminClientDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseDeleteAdminClientDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseDeleteAdminClientListDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseGetAdminClientDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseGetAdminClientListDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseGetClientAddressCheckDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseGetClientDemoModeDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseUpdateAdminClientDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseUpdateClientDemoModeDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResultGetAdminClientDto;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.device.DeviceService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@Slf4j
public class AdminClientController {
  private final ClientService clientService;
  private final DeviceService deviceService;

  public AdminClientController(ClientService clientService, DeviceService deviceService) {
    this.clientService = clientService;
    this.deviceService = deviceService;
  }

  @PostMapping("/admin/clients")
  @Transactional
  @Operation(summary = "클라이언트 생성", description = """
      새로운 클라이언트를 생성합니다.

      **자동 생성 정보:**
      - 클라이언트 이름: 'A' + 우편번호 + 순차 번호 (예: A1234567)
      - 기본 디바이스 자동 생성
      - 에지 디바이스도 선택적으로 생성 가능
      **필수 정보:**
      - zipCode: 우편번호 (7자리)
      - businessName: 사업체명
      - businessRegistrationNumber: 사업자등록번호
      - address: 주소

      **선택 정보:**
      - description: 설명
      - contactInfo: 연락처 정보

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "클라이언트 생성 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseCreateAdminClientDto createClient(
      HttpServletRequest request,
      @Valid @RequestBody RequestCreateAdminClientDto dto, BindingResult bindingResult) throws FireScoutError {

    log.info("clientId: {}", request.getAttribute("clientId"));
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("create Client error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    String zipCode = dto.getZipCode();
    Integer clientCount = clientService.getClientCount();
    String name = 'A' + zipCode + clientCount.toString();
    Boolean eventImage = dto.getEventImage() == null ? true : dto.getEventImage();
    Boolean isCommissioningMode = dto.getIsCommissioningMode() == null ? false : dto.getIsCommissioningMode();
    Boolean isDemoMode = dto.getIsDemoMode() == null ? false : dto.getIsDemoMode();
    Boolean isFireAlertEnabled = dto.getIsFireAlertEnabled() == null ? true : dto.getIsFireAlertEnabled();
    CustomerType customerType = dto.getCustomerType() == null ? CustomerType.GENERAL : dto.getCustomerType();

    Client client = clientService.createClient(name, dto.getDescription(), dto.getAddress(), eventImage,
        isCommissioningMode, isDemoMode, isFireAlertEnabled, zipCode, customerType);

    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    ResponseCreateAdminClientDto responseCreateClientDto = new ResponseCreateAdminClientDto(client, null);

    return responseCreateClientDto;
  }

  @PutMapping("/admin/clients")
  @Operation(summary = "클라이언트 정보 수정", description = """
      기존 클라이언트의 정보를 수정합니다.

      **수정 가능한 정보:**
      - 사업체명
      - 주소 및 우편번호
      - 연락처 정보
      - 설명
      - 활성화 상태
      - 모드 설정 (시운전, 시연, 화재알림)

      **참고:**
      - 클라이언트 이름(name)은 수정 불가
      - 사업자등록번호 수정 불가

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "클라이언트 수정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "클라이언트를 찾을 수 없음")
  })
  public ResponseUpdateAdminClientDto updateClient(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateAdminClientDto dto, BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("create Client error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Client client = clientService.updateClient(
        dto.getId(),
        dto.getName(),
        dto.getDescription(),
        dto.getAddress(),
        dto.getIsActive(),
        dto.getEventImage(),
        dto.getIsCommissioningMode(),
        dto.getIsDemoMode(),
        dto.getIsFireAlertEnabled(),
        dto.getCustomerType());

    ResponseUpdateAdminClientDto response = new ResponseUpdateAdminClientDto(client);
    return response;
  }

  @DeleteMapping("/admin/clients/{id}")
  @Operation(summary = "클라이언트 삭제", description = """
      지정된 클라이언트를 삭제합닄다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 계층적 삭제: 클라이언트 → 디바이스 → 카메라 순서로 삭제

      **영향 범위:**
      - 해당 클라이언트의 모든 디바이스
      - 해당 디바이스의 모든 카메라
      - 관련된 모든 이벤트 데이터는 유지됨

      **권한:**
      - 관리자 권한 필요

      **반환 정보:**
      - 삭제된 클라이언트의 ID
      """, responses = {
      @ApiResponse(responseCode = "200", description = "클라이언트 삭제 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "클라이언트를 찾을 수 없음")
  })
  public ResponseDeleteAdminClientDto deleteClient(
      @PathVariable("id") UUID id,
      HttpServletRequest request) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Client deletedClient = clientService.deleteClient(id);

    ResponseDeleteAdminClientDto response = new ResponseDeleteAdminClientDto(deletedClient.getId());
    return response;
  }

  @DeleteMapping("/admin/clients/batch")
  @Transactional
  @Operation(summary = "클라이언트 일괄 삭제", description = """
      여러 클라이언트를 한 번에 삭제합니다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 각 클라이언트별로 계층적 삭제 진행
      - 트랜잭션 처리로 데이터 일관성 보장

      **처리 방식:**
      - 각 클라이언트별로 개별 삭제 진행
      - 성공/실패 건수를 각각 따로 카운팅
      - 일부 실패해도 전체 롤백하지 않음

      **영향 범위:**
      - 각 클라이언트에 속한 모든 디바이스와 카메라

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "일괄 삭제 처리 완료"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseDeleteAdminClientListDto deleteClients(
      HttpServletRequest request,
      @Valid @RequestBody RequestDeleteAdminClientListDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("delete Clients error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // 배치 삭제 실행
    ResponseDeleteAdminClientListDto response = clientService.deleteClients(dto.getClientIds());

    log.info("Batch client delete completed. Success: {}, Failed: {}",
        response.getSuccessCount(), response.getFailedCount());

    return response;
  }

  @GetMapping("/admin/clients")
  @Operation(summary = "클라이언트 목록 조회", description = """
      등록된 모든 클라이언트의 목록을 페이지네이션으로 조회합니다.

      **조회 내용:**
      - 기본 정보: ID, 이름, 사업체명, 주소
      - 상태 정보: 활성화 여부, 삭제 여부
      - 모드 설정: 시운전, 시연, 화재알림 모드
      - 생성/수정 일시

      **정렬 방식:**
      - 생성일 기준 내림차순 (createdAt DESC)

      **페이지네이션:**
      - page: 페이지 번호 (0부터 시작)
      - size: 페이지 크기 (기본 20)

      **필터링:**
      - 삭제되지 않은 클라이언트만 조회

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "클라이언트 목록 조회 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: 파라미터 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseGetAdminClientListDto getClientList(
      @Valid @ParameterObject RequestGetAdminClientListDto dto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("get Client error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Page<ResultGetAdminClientDto> clientList = clientService.getClientsWithOptionalSearch(
        dto.getKeyword(),
        dto.getPage(),
        dto.getSize());

    ResponseGetAdminClientListDto response = new ResponseGetAdminClientListDto();
    response.setPage(clientList.getNumber());
    response.setSize(clientList.getSize());
    response.setTotalElements(Integer.valueOf((int) clientList.getTotalElements()));
    response.setTotalPages(clientList.getTotalPages());
    response.setClients(clientList.getContent());

    return response;
  }

  @GetMapping("/admin/clients/{id}")
  public ResponseGetAdminClientDto getClient(
      @PathVariable("id") UUID id,
      HttpServletRequest request) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID requestClientId = id;
    ResultGetAdminClientDto result = clientService.getClientWithCounts(requestClientId);
    ResponseGetAdminClientDto response = new ResponseGetAdminClientDto();
    response.setUuid(result.getUuid());
    response.setName(result.getName());
    response.setDescription(result.getDescription());
    response.setAddress(result.getAddress());
    response.setUserCount(result.getUserCount());
    response.setCameraCount(result.getCameraCount());
    response.setCreatedAt(result.getCreatedAt());
    response.setUpdatedAt(result.getUpdatedAt());
    response.setIsActive(result.getIsActive());
    response.setEventImage(result.getEventImage());
    response.setIsCommissioningMode(result.getIsCommissioningMode());
    response.setIsDemoMode(result.getIsDemoMode());
    response.setIsFireAlertEnabled(result.getIsFireAlertEnabled());
    response.setZipCode(result.getZipCode());
    response.setAiboxInstalledAt(result.getAiboxInstalledAt());
    response.setOpenBetaStartedAt(result.getOpenBetaStartedAt());
    response.setReleasedAt(result.getReleasedAt());
    response.setMonitoringStartedAt(result.getMonitoringStartedAt());
    response.setIsDeleted(result.getIsDeleted());
    response.setDeletedAt(result.getDeletedAt());
    response.setCustomerType(result.getCustomerType());

    return response;
  }

  @GetMapping("/admin/clients/address/check")
  public ResponseGetClientAddressCheckDto getClientAddressCheck(
      @Valid @ParameterObject RequestGetClientAddressCheckDto dto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("get Client error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    String address = dto.getAddress();
    Boolean isExist = clientService.checkClientAddress(address);

    ResponseGetClientAddressCheckDto response = new ResponseGetClientAddressCheckDto();
    response.setIsExist(isExist);
    return response;
  }

  @Deprecated
  @GetMapping("/admin/clients/search/{keyword}")
  public ResponseGetAdminClientListDto searchClient(
      @PathVariable("keyword") String keyword,
      @Valid @ParameterObject RequestGetAdminClientListDto dto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    log.warn("This endpoint is deprecated. Use GET /admin/clients with keyword parameter instead.");
    dto.setKeyword(keyword);
    return getClientList(dto, request, bindingResult);
  }

  @PutMapping("/admin/clients/demo-mode")
  @Operation(summary = "클라이언트 데모 모드 설정", description = """
      특정 클라이언트의 데모 모드를 on/off 설정합니다.

      **기능:**
      - 클라이언트의 isDemoMode 플래그 업데이트
      - 데모 시연용 클라이언트 설정

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "데모 모드 설정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "클라이언트를 찾을 수 없음")
  })
  public ResponseUpdateClientDemoModeDto updateClientDemoMode(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateClientDemoModeDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Client client = clientService.getClientById(dto.getClientId());
    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    Client updatedClient = clientService.updateClient(
        client.getId(),
        client.getName(),
        client.getDescription(),
        client.getAddress(),
        client.getIsActive(),
        client.getEventImage(),
        client.getIsCommissioningMode(),
        dto.getIsDemoMode(),
        client.getIsFireAlertEnabled(),
        client.getCustomerType());

    if (dto.getIsDemoMode()) {
      deviceService.activateDemoMode(dto.getClientId());
    } else {
      deviceService.deactivateDemoMode(dto.getClientId());
    }

    return new ResponseUpdateClientDemoModeDto(
        updatedClient.getId(),
        updatedClient.getName(),
        updatedClient.getIsDemoMode());
  }

  @GetMapping("/admin/clients/{id}/demo-mode")
  @Operation(summary = "클라이언트 데모 모드 확인", description = """
      특정 클라이언트의 데모 모드 상태를 확인합니다.

      **반환 정보:**
      - 클라이언트 ID, 이름, 데모 모드 상태

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "데모 모드 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "클라이언트를 찾을 수 없음")
  })

  public ResponseGetClientDemoModeDto getClientDemoMode(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Client client = clientService.getClientById(id);
    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return new ResponseGetClientDemoModeDto(
        client.getId(),
        client.getName(),
        client.getIsDemoMode());
  }
}
