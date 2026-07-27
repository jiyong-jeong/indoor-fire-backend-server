package com.alchera.indoor_fire.controller.internal.device;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.device.RequestCreateAdminDeviceDto;
import com.alchera.indoor_fire.dto.request.internal.device.RequestCreateAdminDeviceTokenDto;
import com.alchera.indoor_fire.dto.request.internal.device.RequestDeleteAdminDeviceListDto;
import com.alchera.indoor_fire.dto.request.internal.device.RequestGetAdminDeviceListDto;
import com.alchera.indoor_fire.dto.request.internal.device.RequestTriggerDeviceUpdateDto;
import com.alchera.indoor_fire.dto.request.internal.device.RequestUpdateAdminDeviceDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultDeviceDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseCreateDeviceTokenDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseCreateAdminDeviceDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseDeleteAdminDeviceListDto;

import com.alchera.indoor_fire.dto.response.internal.device.ResponseGetAdminDeviceDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseGetAdminDeviceListDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseTriggerDeviceUpdateDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseUpdateAdminDeviceDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResultGetAdminDeviceDto;
import com.alchera.indoor_fire.service.device.DeviceService;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.github.GitHubActionsService;
import com.alchera.indoor_fire.util.jwt.JwtUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
public class AdminDeviceController {
  private final DeviceService deviceService;
  private final ClientService clientService;
  private final GitHubActionsService gitHubActionsService;
  private final JwtUtil jwtUtil;

  public AdminDeviceController(
      DeviceService deviceService,
      ClientService clientService,
      GitHubActionsService gitHubActionsService,
      JwtUtil jwtUtil) {
    this.deviceService = deviceService;
    this.clientService = clientService;
    this.gitHubActionsService = gitHubActionsService;
    this.jwtUtil = jwtUtil;
  }

  @GetMapping("/admin/devices")
  @Operation(summary = "디바이스 목록 조회", description = """
      등록된 디바이스 목록을 조회합니다.

      **조회 내용:**
      - 기본 정보: ID, 이름, 설명
      - 상태 정보: 활성화 여부, 삭제 여부
      - 설정 정보: 감지 임계값, 이미지 캔처 설정
      - 버전 정보: AI Box, Detection API Service 버전
      - 연결 정보: 접속 IP, 인증 정보

      **필터링 옵션:**
      - clientId: 특정 클라이언트의 디바이스만 조회
      - 비어있으면 모든 디바이스 조회

      **페이지네이션:**
      - page: 페이지 번호 (0부터 시작)
      - size: 페이지 크기

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "디바이스 목록 조회 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: 파라미터 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseGetAdminDeviceListDto getDeviceList(
      @Valid @ParameterObject RequestGetAdminDeviceListDto dto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("get Device List error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID requestClientId = dto.getClientId();

    Page<Device> devicePage = deviceService.getDeviceListWithPagination(
        requestClientId,
        dto.getPage() != null ? dto.getPage() : 0,
        dto.getSize() != null ? dto.getSize() : 10);

    List<ResultGetAdminDeviceDto> resultDeviceDtos = new ArrayList<>();
    for (Device device : devicePage.getContent()) {
      ResultGetAdminDeviceDto resultDeviceDto = new ResultGetAdminDeviceDto(device);
      resultDeviceDtos.add(resultDeviceDto);
    }

    ResponseGetAdminDeviceListDto response = new ResponseGetAdminDeviceListDto();
    response.setPage(devicePage.getNumber());
    response.setSize(devicePage.getSize());
    response.setTotalElements((int) devicePage.getTotalElements());
    response.setTotalPages(devicePage.getTotalPages());
    response.setDevices(resultDeviceDtos);

    return response;
  }

  @GetMapping("/admin/devices/{id}")
  @Operation(summary = "디바이스 상세 정보 조회", description = """
      특정 디바이스의 상세 정보를 조회합니다.

      **조회 내용:**
      - 기본 정보: ID, 이름, 설명
      - 소속 클라이언트 정보
      - 상태 설정: 활성화 여부, 삭제 여부
      - 감지 임계값: 화재, 연기, 인물, 차량 번호판
      - 이미지 설정: 캐처 간격, 업로드 여부
      - 모드 설정: VLM, 추론, 비식별화 모드
      - 연결 정보: IP, 인증 정보, 작업 디렉토리
      - 버전 정보: AI Box, Detection API Service
      - 생성/수정 일시

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "디바이스 상세 정보 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "디바이스를 찾을 수 없음 (CODE_07)")
  })
  public ResponseGetAdminDeviceDto getDeviceDetail(
      @PathVariable("id") UUID deviceId,
      HttpServletRequest request) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Device device = deviceService.getDeviceDetail(deviceId);
    ResponseGetAdminDeviceDto response = new ResponseGetAdminDeviceDto(device);

    return response;
  }

  @PostMapping("/admin/devices")
  @Operation(summary = "디바이스 생성", description = """
      새로운 디바이스를 생성합니다.

      **필수 정보:**
      - clientId: 디바이스를 연결할 클라이언트 ID
      - name: 디바이스 이름 (클라이언트 내 유일)
      - accessIp: 디바이스 IP 주소

      **선택 정보:**
      - description: 디바이스 설명
      - 감지 임계값: fireThreshold, smokeThreshold, personThreshold, plateThreshold
      - 이미지 설정: isCapturedImageUpload, imageCaptureInterval
      - 모드 설정: isVlmBypass, isInferenceBypass, isAnonymizationBypass
      - 접속 설정: accessName (사용자명), accessPassword (비밀번호)

      **기본값:**
      - 모든 감지 임계값: 0.1
      - 이미지 캐처 간격: 10초
      - 모든 모드: false (비활성화)
      - 활성 상태: true
      - accessName: alchera (기본 사용자명)
      - accessPassword: (기본값 제공됨)
      - deviceWorkingDirectoryPath: /home/alchera/work/ai-box (기본 작업 디렉토리)

      **자동 처리:**
      - 디바이스 생성 후 자동으로 업데이트 트리거 실행
      - GitHub Actions를 통한 디바이스 설정 배포

      **보안:**
      - accessPassword는 AES-128 암호화로 데이터베이스에 안전하게 저장됩니다
      - API 응답에서는 패스워드가 마스킹(****)되어 반환됩니다
      - 실제 패스워드는 디바이스 접속 시에만 복호화되어 사용됩니다

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "디바이스 생성 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, 중복된 디바이스 이름)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "클라이언트를 찾을 수 없음 (CODE_07)")
  })
  public ResponseCreateAdminDeviceDto createDevice(
      @Valid @RequestBody RequestCreateAdminDeviceDto requestCreateDeviceDto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("create Device error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // Set default access credentials if not provided
    String accessName = requestCreateDeviceDto.getAccessName() != null ? requestCreateDeviceDto.getAccessName()
        : "alchera";
    String accessPassword = requestCreateDeviceDto.getAccessPassword() != null
        ? requestCreateDeviceDto.getAccessPassword()
        : "@lchera0609";

    Device device = deviceService.createDevice(requestCreateDeviceDto.getClientId(),
        requestCreateDeviceDto.getName(), requestCreateDeviceDto.getDescription(),
        requestCreateDeviceDto.getFireThreshold(),
        requestCreateDeviceDto.getSmokeThreshold(),
        requestCreateDeviceDto.getPersonThreshold(),
        requestCreateDeviceDto.getPlateThreshold(),
        requestCreateDeviceDto.getIsActive(),
        requestCreateDeviceDto.getIsCapturedImageUpload(),
        requestCreateDeviceDto.getImageCaptureInterval(),
        requestCreateDeviceDto.getIsVlmBypass(),
        requestCreateDeviceDto.getIsInferenceBypass(),
        requestCreateDeviceDto.getIsAnonymizationBypass(),
        requestCreateDeviceDto.getAccessIp(),
        accessName,
        accessPassword);

    // Trigger device update after creation
    try {
      // Generate device token
      String deviceToken = jwtUtil.generateDeviceToken(device);

      // Set default working directory if not provided
      String workingDirectory = device.getDeviceWorkingDirectoryPath() != null ? device.getDeviceWorkingDirectoryPath()
          : "/home/alchera/work/ai-box";

      // Trigger GitHub Actions
      String triggerResult = gitHubActionsService.triggerDeviceUpdate(
          device.getAccessIp(),
          device.getAccessName(),
          device.getAccessPassword(),
          workingDirectory,
          deviceToken);

      log.info("Device update triggered successfully for device: {} with result: {}",
          device.getId(), triggerResult);
    } catch (Exception e) {
      // Log error but don't fail device creation
      log.error("Failed to trigger device update for device: {}", device.getId(), e);
    }

    ResponseCreateAdminDeviceDto responseCreateDeviceDto = new ResponseCreateAdminDeviceDto(device);

    return responseCreateDeviceDto;
  }

  @PostMapping("/admin/devices/token")
  public ResponseCreateDeviceTokenDto createDeviceToken(
      @Valid @RequestBody RequestCreateAdminDeviceTokenDto requestCreateDeviceTokenDto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("create Device Token error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID deviceId = UUID.fromString(requestCreateDeviceTokenDto.getDeviceId());
    Device device = deviceService.getDeviceById(deviceId);
    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_03);
    }

    String token = jwtUtil.generateDeviceToken(device);
    ResponseCreateDeviceTokenDto response = new ResponseCreateDeviceTokenDto();
    response.setToken(token);
    return response;
  }

  @PutMapping("/admin/devices")
  @Operation(summary = "디바이스 정보 수정", description = """
      기존 디바이스의 설정 정보를 수정합니다.

      **수정 가능한 정보:**
      - 기본 정보: 이름, 설명, 활성화 상태
      - 감지 임계값: 화재, 연기, 인물, 차량번호판 감지
      - 이미지 설정: 캐처 간격(초), 업로드 여부
      - 모드 설정: VLM 모드, 추론 모드, 비식별화 모드
      - 연결 설정: 접속 IP, 접속 사용자명, 접속 비밀번호, 작업 디렉토리
      - 버전 관리: AI Box 및 Detection API Service 버전
      - 연결 상태: CONNECTED(정상 접속됨), FAILED(연결 실패), UNKNOWN(상태 판단 불가)

      **버전 관리 기능:**
      - 버전 변경 시 업데이트 이력 자동 생성
      - 업데이트 시작/완료 시간 추적

      **필수 정보:**
      - id: 수정할 디바이스 ID

      **자동 처리:**
      - 디바이스 수정 후 자동으로 업데이트 트리거 실행
      - GitHub Actions를 통한 디바이스 설정 배포

      **보안:**
      - accessPassword 수정 시 새로운 값이 AES-128 암호화되어 저장됩니다
      - 기존 패스워드는 덮어쓰여지며 복구 불가능합니다
      - null 값 전송 시 패스워드는 변경되지 않습니다

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "디바이스 수정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "디바이스를 찾을 수 없음 (CODE_07)")
  })
  public ResponseUpdateAdminDeviceDto updateDevice(
      @Valid @RequestBody RequestUpdateAdminDeviceDto requestUpdateDeviceDto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("update Device error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Device device = deviceService.updateDevice(
        requestUpdateDeviceDto.getId(),
        requestUpdateDeviceDto.getName(),
        requestUpdateDeviceDto.getDescription(),
        requestUpdateDeviceDto.getIsActive(),
        requestUpdateDeviceDto.getIsVlmBypass(),
        requestUpdateDeviceDto.getIsCapturedImageUpload(),
        requestUpdateDeviceDto.getIsInferenceBypass(),
        requestUpdateDeviceDto.getIsAnonymizationBypass(),
        requestUpdateDeviceDto.getFireThreshold(),
        requestUpdateDeviceDto.getSmokeThreshold(),
        requestUpdateDeviceDto.getPersonThreshold(),
        requestUpdateDeviceDto.getPlateThreshold(),
        requestUpdateDeviceDto.getImageCaptureInterval(),
        requestUpdateDeviceDto.getAccessIp(),
        requestUpdateDeviceDto.getAccessName(),
        requestUpdateDeviceDto.getAccessPassword(),
        requestUpdateDeviceDto.getDeviceWorkingDirectoryPath(),
        requestUpdateDeviceDto.getAiBoxVersion(),
        requestUpdateDeviceDto.getAiBoxUpdatedAt(),
        requestUpdateDeviceDto.getAiBoxCreatedAt(),
        requestUpdateDeviceDto.getDetectionApiServiceVersion(),
        requestUpdateDeviceDto.getDetectionApiServiceUpdatedAt(),
        requestUpdateDeviceDto.getDetectionApiServiceCreatedAt(),
        requestUpdateDeviceDto.getCreatedAt(),
        requestUpdateDeviceDto.getConnectionStatus());

    // Trigger device update after updating device information
    try {
      // Generate device token
      String deviceToken = jwtUtil.generateDeviceToken(device);

      // Set default working directory if not provided
      String workingDirectory = device.getDeviceWorkingDirectoryPath() != null ? device.getDeviceWorkingDirectoryPath()
          : "/home/alchera/work/ai-box";

      // Trigger GitHub Actions
      String triggerResult = gitHubActionsService.triggerDeviceUpdate(
          device.getAccessIp(),
          device.getAccessName(),
          device.getAccessPassword(),
          workingDirectory,
          deviceToken);

      log.info("Device update triggered successfully for device: {} with result: {}",
          device.getId(), triggerResult);
    } catch (Exception e) {
      // Log error but don't fail device update
      log.error("Failed to trigger device update for device: {}", device.getId(), e);
    }

    ResponseUpdateAdminDeviceDto response = new ResponseUpdateAdminDeviceDto(device);
    return response;
  }

  @DeleteMapping("/admin/devices/{id}")
  @Operation(summary = "디바이스 삭제", description = """
      지정된 디바이스를 삭제합니다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 계층적 삭제: 디바이스 → 관련된 모든 카메라 삭제

      **삭제 순서:**
      1. 해당 디바이스에 연결된 모든 카메라 소프트 삭제
      2. 디바이스 자체를 소프트 삭제
      3. 삭제 시간(deletedAt) 및 수정 시간(updatedAt) 설정

      **영향 범위:**
      - 해당 디바이스의 모든 카메라
      - 관련된 모든 이벤트 데이터는 유지됨
      - S3에 저장된 이미지 파일은 별도 처리 필요

      **권한:**
      - 관리자 권한 필요

      **반환 정보:**
      - 삭제된 디바이스의 전체 정보 (삭제 시간 포함)
      """, responses = {
      @ApiResponse(responseCode = "200", description = "디바이스 삭제 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "디바이스를 찾을 수 없음 (CODE_07)")
  })
  public ResponseUpdateAdminDeviceDto deleteDevice(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Device device = deviceService.deleteDevice(id);

    ResponseUpdateAdminDeviceDto response = new ResponseUpdateAdminDeviceDto(device);
    return response;
  }

  @PostMapping("/admin/devices/update-trigger")
  @Operation(summary = "디바이스 업데이트 트리거", description = """
      GitHub Actions를 통해 디바이스 업데이트를 트리거합니다.

      **기능:**
      - 지정된 디바이스의 정보를 이용하여 GitHub Actions 워크플로우 실행
      - 디바이스 토큰 자동 생성 및 전달
      - SSH를 통한 원격 스크립트 실행

      **필수 정보:**
      - deviceId: 업데이트할 디바이스 ID

      **자동 매핑되는 정보:**
      - target_host: device.accessIp
      - ssh_user: device.accessName
      - ssh_password: device.accessPassword (복호화됨)
      - script_path: device.deviceWorkingDirectoryPath
      - cloud_api_token: 자동 생성된 디바이스 토큰
      - force_restart: true (고정값)

      **GitHub 환경변수 필요:**
      - github.token: GitHub Personal Access Token

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "GitHub Actions 워크플로우 트리거 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "디바이스를 찾을 수 없음 (CODE_07)"),
      @ApiResponse(responseCode = "500", description = "서버 오류 (CODE_10: GitHub API 호출 실패)")
  })
  public ResponseTriggerDeviceUpdateDto triggerDeviceUpdate(
      @Valid @RequestBody RequestTriggerDeviceUpdateDto requestDto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("trigger Device Update error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // 디바이스 정보 조회
    Device device = deviceService.getDeviceDetail(requestDto.getDeviceId());

    // 디바이스 토큰 생성
    String deviceToken = jwtUtil.generateDeviceToken(device);

    // GitHub Actions 트리거
    String result = gitHubActionsService.triggerDeviceUpdate(
        device.getAccessIp(), // target_host
        device.getAccessName(), // ssh_user
        device.getAccessPassword(), // ssh_password (자동 복호화됨)
        device.getDeviceWorkingDirectoryPath(), // script_path
        deviceToken // cloud_api_token
    );

    return new ResponseTriggerDeviceUpdateDto(true, result, "dispatched");
  }

  @DeleteMapping("/admin/devices/batch")
  @Operation(summary = "디바이스 일괄 삭제", description = """
      여러 디바이스를 한 번에 삭제합니다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 디바이스 삭제 시 해당 디바이스에 속한 모든 카메라도 함께 삭제
      - 대량 삭제 시 개별 처리로 부분 실패 허용

      **처리 방식:**
      - 각 디바이스별로 개별 삭제 진행
      - 성공/실패 건수를 각각 따로 카운팅
      - 일부 실패해도 전체 롤백하지 않음

      **요청 데이터:**
      - deviceIds: 삭제할 디바이스 ID 배열

      **반환 정보:**
      - 전체 요청 개수
      - 성공 개수
      - 실패 개수
      - 성공/실패한 디바이스 ID 목록

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "일괄 삭제 처리 완료 (성공/실패 건수 포함)"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, 빈 배열)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseDeleteAdminDeviceListDto deleteDevices(
      HttpServletRequest request,
      @Valid @RequestBody RequestDeleteAdminDeviceListDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("delete Devices error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    ResponseDeleteAdminDeviceListDto response = deviceService.deleteDevices(dto.getDeviceIds());

    log.info("Deleted devices: {}, Failed devices: {}",
        response.getSuccessCount(), response.getFailedCount());

    return response;
  }
}