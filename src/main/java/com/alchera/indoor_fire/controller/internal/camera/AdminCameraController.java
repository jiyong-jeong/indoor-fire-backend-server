package com.alchera.indoor_fire.controller.internal.camera;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestCreateAdminCameraDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestDeleteAdminCameraListDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestGetAdminCameraListDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestSearchAdminCameraDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestUpdateAdminCameraDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestUpdateCameraDemoModeDto;
import com.alchera.indoor_fire.dto.request.internal.camera.RequestGetDemoModeCamerasDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultCameraDto;
import com.alchera.indoor_fire.dto.response.external.camera.ResponseGetCameraConfigDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseCreateAdminCameraBulkDto;
import com.alchera.indoor_fire.dto.response.internal.camera.CameraValidationResult;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseCreateAdminCameraDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseDeleteAdminCameraDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseDeleteAdminCameraListDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseGetAdminCameraCaptureDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseGetAdminCameraDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseGetAdminCameraListDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseGetDemoModeCamerasDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseUpdateAdminCameraDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseUpdateCameraDemoModeDto;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseValidateCsvDto;
import com.alchera.indoor_fire.dto.response.internal.camera.CameraDemoModeResult;
import com.alchera.indoor_fire.dto.response.internal.camera.ResultCreateAdminCameraDto;
import com.alchera.indoor_fire.service.device.DeviceService;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.s3.S3Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import com.fasterxml.jackson.databind.ObjectMapper;

@RestController
@Slf4j
public class AdminCameraController {

  // Helper class for client and device pairing
  private static class ClientAndDevice {
    private final Client client;
    private final Device device;

    public ClientAndDevice(Client client, Device device) {
      this.client = client;
      this.device = device;
    }

    public Client getClient() {
      return client;
    }

    public Device getDevice() {
      return device;
    }
  }

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final CameraService cameraService;
  private final DeviceService deviceService;
  private final ClientService clientService;
  private final S3Service s3Service;
  private final String currentDirectoryName = "current";

  @Value("${cloud.storage.s3.bucket.name}")
  private String bucketName;

  public AdminCameraController(
      CameraService cameraService,
      DeviceService deviceService,
      ClientService clientService, S3Service s3Service) {
    this.cameraService = cameraService;
    this.deviceService = deviceService;
    this.clientService = clientService;
    this.s3Service = s3Service;
  }

  @PostMapping("/admin/cameras")
  @Operation(summary = "카메라 생성", description = """
      새로운 카메라를 생성합니다.

      **주요 기능:**
      - 특정 클라이언트의 디바이스에 카메라 추가
      - deviceId가 없으면 해당 클라이언트의 기본 디바이스에 자동 할당
      - 네트워크, 스트리밍, 위치, 비디오 정보 설정

      **권한:**
      - 관리자 권한 필요

      **필수 정보:**
      - clientId: 카메라를 추가할 클라이언트 ID
      - name: 카메라 이름
      - networkInfo.url: 네트워크 RTSP URL
      - positionInfo: 위치 정보 (building, floor, detail)
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 생성 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, CODE_07: 기본 디바이스를 찾을 수 없음)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseCreateAdminCameraDto createCamera(
      HttpServletRequest request,
      @Valid @RequestBody RequestCreateAdminCameraDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID requestedClientId = dto.getClientId();

    UUID requestedDeviceId = dto.getDeviceId();
    if (dto.getDeviceId() == null) {

      Device device = deviceService.getDefaultDevice(requestedClientId);

      if (device == null) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      requestedDeviceId = device.getId();
    }

    Camera camera = cameraService.createCamera(
        requestedDeviceId,
        dto.getStatus(),
        dto.getName(),
        dto.getDescription(),
        dto.getNetworkInfo(),
        dto.getPositionInfo(),
        dto.getStreamingInfo(),
        dto.getVideoInfo(),
        dto.getType(),
        dto.getIsAutoThresholdAdjustment(),
        dto.getCameraIsInference());

    ResponseCreateAdminCameraDto response = new ResponseCreateAdminCameraDto(camera);
    return response;
  }

  @PutMapping("/admin/cameras")
  @Operation(summary = "카메라 정보 수정", description = """
      기존 카메라의 정보를 수정합니다.

      **수정 가능한 정보:**
      - 카메라 상태 및 이름
      - 네트워크 설정 (IP, URL, 인증 정보)
      - 스트리밍 설정
      - 위치 정보 (building, floor, detail)
      - 비디오 저장 설정
      - 감지 임계값 설정
      - 소속 디바이스 변경 (deviceId)

      **권한:**
      - 관리자 권한 필요

      **필수 정보:**
      - id: 수정할 카메라 ID
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 수정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, 존재하지 않는 카메라 ID)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseUpdateAdminCameraDto updateCamera(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateAdminCameraDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Camera camera = cameraService.updateCamera(
        dto.getId(),
        dto.getStatus(),
        dto.getName(),
        dto.getDescription(),
        dto.getNetworkInfo(),
        dto.getPositionInfo(),
        dto.getStreamingInfo(),
        dto.getVideoInfo(),
        dto.getEventThreshold(),
        dto.getDeviceId(),
        dto.getType(),
        dto.getIsAutoThresholdAdjustment(),
        dto.getCameraIsInference());

    ResponseUpdateAdminCameraDto response = new ResponseUpdateAdminCameraDto(camera);
    return response;
  }

  @GetMapping("/admin/cameras/{id}")
  @Operation(summary = "카메라 상세 정보 조회", description = """
      특정 카메라의 상세 정보를 조회합니다.

      **포함되는 정보:**
      - 기본 정보: ID, 이름, 설명, 상태
      - 네트워크 설정: IP, URL, 인증 정보
      - 스트리밍 설정: URL, 인증 정보
      - 위치 정보: building, floor, detail
      - 비디오 설정: 저장 여부, 기간
      - 감지 임계값 설정
      - 생성/수정 일시

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 상세 정보 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "카메라를 찾을 수 없음")
  })
  public ResponseGetAdminCameraDto getCamera(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID requestedCameraId = id;

    Camera camera = cameraService.getCameraDetail(requestedCameraId);

    ResponseGetAdminCameraDto response = new ResponseGetAdminCameraDto(camera);
    return response;
  }

  @GetMapping("/admin/cameras/capture/{id}")
  @Operation(summary = "카메라 라이브 이미지 캡처", description = """
      지정된 카메라에서 현재 찍힌 이미지를 실시간으로 가져옵니다.

      **기능:**
      - S3에서 카메라의 최신 이미지 다운로드
      - Base64 형식으로 인코딩하여 반환
      - 네트워크 비용 절약을 위한 압축 형식

      **사용 사례:**
      - 대시보드 라이브 뷰
      - 카메라 상태 확인
      - 실시간 모니터링

      **권한:**
      - 관리자 권한 필요

      **주의사항:**
      - 카메라가 비활성 상태이거나 이미지가 없으면 에러 반환
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 이미지 캡처 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "카메라를 찾을 수 없음 (CODE_07)"),
      @ApiResponse(responseCode = "500", description = "S3 이미지 다운로드 실패 또는 이미지 처리 오류 (CODE_08)")
  })
  public ResponseGetAdminCameraCaptureDto getCameraCapture(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID requestedCameraId = id;

    Camera camera = cameraService.getCameraDetail(requestedCameraId);
    if (camera == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    String filePath = currentDirectoryName + "/" + requestedCameraId;
    byte[] imageData = null;
    String base64Image = null;
    try {
      imageData = s3Service.getObject(bucketName, filePath);
      if (imageData == null || imageData.length == 0) {
        log.error("Failed to get image from S3");
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      base64Image = Base64.getEncoder().encodeToString(imageData);
    } catch (Exception e) {
      log.error("Error capturing camera image: {}", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_08);
    }

    ResponseGetAdminCameraCaptureDto response = new ResponseGetAdminCameraCaptureDto();
    response.setBase64Image(base64Image);
    return response;
  }

  @GetMapping("/admin/cameras/live/{cameraId}")
  @Operation(summary = "카메라 실시간 이미지 조회 (새 경로)", description = """
      지정된 카메라에서 실시간 이미지를 가져옵니다.
      **경로 형식:** current/{clientId}/{cameraId}
      **기능:**
      - S3에서 카메라의 최신 이미지 다운로드
      - Base64 형식으로 인코딩하여 반환
      - 새로운 S3 경로 구조 지원
      **사용 사례:**
      - 실시간 모니터링 대시보드
      - 카메라 상태 확인
      - 라이브 뷰 기능
      **권한:**
      - 관리자 권한 필요
      **주의사항:**
      - 카메라가 비활성 상태이거나 이미지가 없으면 에러 반환
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 실시간 이미지 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "카메라를 찾을 수 없음 (CODE_07)"),
      @ApiResponse(responseCode = "500", description = "S3 이미지 다운로드 실패 또는 이미지 처리 오류 (CODE_08)")
  })
  public ResponseGetAdminCameraCaptureDto getCameraLiveImage(
      HttpServletRequest request,
      @PathVariable("cameraId") UUID cameraId) throws FireScoutError {

    UUID adminClientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(adminClientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    // 카메라 정보 조회 및 검증
    Camera camera = cameraService.getCameraDetail(cameraId);
    if (camera == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // 카메라가 속한 클라이언트 ID 조회
    Device device = camera.getDevice();
    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    Client client = device.getClient();
    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // S3 경로: current/{clientId}/{cameraId}
    String filePath = currentDirectoryName + "/" + client.getId() + "/" + cameraId;
    byte[] imageData = null;
    String base64Image = null;

    try {
      imageData = s3Service.getObject(bucketName, filePath);
      if (imageData == null || imageData.length == 0) {
        log.error("Failed to get live image from S3 for camera: {} at path: {}", cameraId, filePath);
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      base64Image = Base64.getEncoder().encodeToString(imageData);
      log.debug("Successfully retrieved live image for camera: {} from path: {}", cameraId, filePath);
    } catch (Exception e) {
      log.error("Error retrieving live camera image for camera {}: {}", cameraId, e.getMessage(), e);
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    ResponseGetAdminCameraCaptureDto response = new ResponseGetAdminCameraCaptureDto();
    response.setBase64Image(base64Image);
    return response;
  }

  @GetMapping("/admin/cameras")
  @Operation(summary = "카메라 목록 조회 및 검색", description = """
      카메라 목록을 조회하거나 다양한 조건으로 검색합니다.

      **조회 모드:**
      1. **전체 조회**: clientId만 지정하면 해당 클라이언트의 모든 카메라
      2. **디바이스별 조회**: clientId + deviceId 지정
      3. **검색 모드**: 카메라 이름, 위치 정보로 검색

      **검색 가능한 필드:**
      - name: 카메라 이름 (부분 매칭)
      - building: 빌딩명
      - floor: 층수
      - detail: 상세 위치

      **페이지네이션:**
      - page: 페이지 번호 (0부터 시작)
      - size: 페이지 크기 (기본 20)

      **정렬 (옵션):**
      - sortBy: 정렬 기준 필드. 허용값 `createdAt`, `name`. 미지정 시 `createdAt`
      - sortDirection: 정렬 방향. `ASC` 또는 `DESC`. 미지정 시 `DESC`
      - 페이지네이션 안정화를 위해 동순위 시 `id DESC`로 보조 정렬
      - 허용되지 않은 필드/방향 값 전달 시 400 (CODE_01)

      **반환 정보:**
      - 카메라 목록 (기본 정보 + 위치 + 네트워크 정보)
      - 전체 개수, 페이지 정보

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 목록 조회 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: 파라미터 에러, 유효하지 않은 clientId/deviceId, 허용되지 않은 sortBy/sortDirection)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseGetAdminCameraListDto getCameraList(@Valid @ParameterObject RequestGetAdminCameraListDto dto,
      HttpServletRequest request,
      BindingResult bindingResult)
      throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID requestedDeviceId = dto.getDeviceId();
    UUID requestedClientId = dto.getClientId();

    // Device와 Client 소유권 검증 (deviceId가 있는 경우)
    if (requestedDeviceId != null && requestedClientId != null) {
      Device device = deviceService.getDeviceById(requestedDeviceId);
      if (device == null) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      Client clientByDevice = device.getClient();
      UUID clientIdByDevice = clientByDevice.getId();
      if (!clientIdByDevice.equals(requestedClientId)) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
    }

    // 통합된 카메라 조회/검색 서비스 호출
    Page<Camera> cameras = cameraService.getCamerasWithOptionalSearch(
        requestedDeviceId,
        requestedClientId,
        dto.getName(),
        dto.getBuilding(),
        dto.getFloor(),
        dto.getDetail(),
        dto.getPage(),
        dto.getSize(),
        dto.getSortBy(),
        dto.getSortDirection());

    ResponseGetAdminCameraListDto response = new ResponseGetAdminCameraListDto();
    List<ResultCameraDto> result = new ArrayList<>();
    for (Camera cameraInfo : cameras) {
      result.add(new ResultCameraDto(cameraInfo));
    }

    response.setCamera(result);
    response.setTotalPages(cameras.getTotalPages());
    response.setTotalElements((int) cameras.getTotalElements());
    response.setPage(cameras.getNumber());
    response.setSize(cameras.getSize());

    return response;
  }

  @GetMapping("/admin/cameras/config/{id}")
  @Operation(summary = "디바이스별 카메라 설정 조회", description = """
      특정 디바이스에 등록된 카메라들의 설정 정보를 조회합니다.

      **응답 데이터:**
      - 카메라 UUID와 RTSP URL 정보 반환
      - 스트리밍 URL 우선, 없으면 네트워크 URL 사용

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 설정 조회 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청"),
      @ApiResponse(responseCode = "401", description = "인증 실패"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "디바이스를 찾을 수 없음")
  })
  public ResponseGetCameraConfigDto getCameraConfig(
      HttpServletRequest request,
      @Parameter(description = "디바이스 ID", required = true, example = "123e4567-e89b-12d3-a456-426614174000") @PathVariable("id") UUID deviceId)
      throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    // 디바이스 존재 및 권한 확인
    Device device = deviceService.getDeviceById(deviceId);
    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // 해당 디바이스의 카메라 목록 조회
    List<Camera> allCameraList = cameraService.getCameraByDevice(deviceId, 0, Integer.MAX_VALUE).getContent();

    ArrayList<Map<String, String>> cameraConfigList = new ArrayList<>();
    for (Camera camera : allCameraList) {
      Map<String, String> config = new HashMap<>();
      UUID cameraId = camera.getId();
      String streamingRtspUrl = camera.getStreamingInfo() != null ? camera.getStreamingInfo().getUrl() : null;
      String networkRtspUrl = camera.getNetworkInfo() != null ? camera.getNetworkInfo().getUrl() : null;

      String rtspUrl = streamingRtspUrl != null ? streamingRtspUrl : networkRtspUrl;

      config.put("uuid", cameraId.toString());
      config.put("rtsp_url", rtspUrl);
      cameraConfigList.add(config);
    }

    ResponseGetCameraConfigDto response = new ResponseGetCameraConfigDto();
    response.setCameras(cameraConfigList);
    return response;
  }

  @DeleteMapping("/admin/cameras/{id}")
  @Operation(summary = "카메라 삭제", description = """
      지정된 카메라를 삭제합니다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 실제 데이터는 남아있고 isDeleted 플래그만 설정
      - 삭제된 카메라는 일반적인 조회에서 숨겨짐

      **영향 범위:**
      - 해당 카메라의 모든 이벤트 데이터 유지
      - S3에 저장된 이미지 파일은 별도 처리 필요

      **권한:**
      - 관리자 권한 필요

      **반환 정보:**
      - 삭제된 카메라의 ID와 생성 일시
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 삭제 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "카메라를 찾을 수 없음")
  })
  public ResponseDeleteAdminCameraDto deleteCamera(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Camera deletedCamera = cameraService.deleteCamera(id);
    ResponseDeleteAdminCameraDto response = new ResponseDeleteAdminCameraDto(deletedCamera.getId(),
        deletedCamera.getCreatedAt());
    return response;
  }

  @DeleteMapping("/admin/cameras/batch")
  @Transactional
  @Operation(summary = "카메라 일괄 삭제", description = """
      여러 카메라를 한 번에 삭제합니다.

      **삭제 방식:**
      - 소프트 삭제 (Soft Delete)
      - 대량 삭제 시 트랜잭션 처리로 데이터 일관성 보장

      **처리 방식:**
      - 각 카메라별로 개별 삭제 진행
      - 성공/실패 건수를 각각 따로 카운팅
      - 일부 실패해도 전체 롤백하지 않음

      **요청 데이터:**
      - cameraIds: 삭제할 카메라 ID 배열

      **반환 정보:**
      - 전체 요청 개수
      - 성공 개수
      - 실패 개수
      - 상세 결과 목록

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "일괄 삭제 처리 완료 (성공/실패 건수 포함)"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, 빈 배열)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseDeleteAdminCameraListDto deleteCameras(
      HttpServletRequest request,
      @Valid @RequestBody RequestDeleteAdminCameraListDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("delete Clients error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    ResponseDeleteAdminCameraListDto response = cameraService.deleteCameras(dto.getCameraIds());

    log.info("Deleted cameras: {}, Failed cameras: {}",
        response.getSuccessCount(), response.getFailedCount());

    return response;
  }

  @PostMapping(value = "/admin/cameras/file/csv/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(summary = "CSV 파일 검증", description = """
      CSV 파일을 업로드하여 각 행의 유효성을 검증합니다.
      실제 등록은 수행하지 않고 검증 결과만 반환합니다.

      **처리 과정:**
      - 모든 CSV 행을 검증하여 유효/무효 분류
      - 각 행에 대한 상세 검증 결과 제공

      **CSV 파일 형식 (13개 필드):**
      ```
      aiBoxName,name,streamingUrl,description,building,floor,detail,ipAddress,port,networkUrl,resolution,frameRate,type
      ```

      **필드 설명:**
      - **aiBoxName** (필수): 클라이언트 이름 (예: A1147379, A1147379-1, A1147379-2)
      - **name** (필수): 카메라 이름
      - **streamingUrl** (필수): 스트리밍 RTSP URL
      - **description** (선택): 카메라 설명
      - **building** (필수): 빌딩명
      - **floor** (필수): 층수
      - **detail** (필수): 상세위치
      - **ipAddress** (선택): 카메라 IP 주소
      - **port** (선택): 포트 번호
      - **networkUrl** (선택): 네트워크 URL
      - **resolution** (선택): 해상도 (예: 1920x1080)
      - **frameRate** (선택): 프레임 수 (예: 30fps)

      **응답 구조:**
      - **validRows**: 검증을 통과한 행 정보
      - **invalidRows**: 검증에 실패한 행 정보 (오류 메시지 포함)
      - **totalRows**: 전체 처리된 행 수
      - **validCount**: 유효한 행 수
      - **invalidCount**: 무효한 행 수
      **검증 규칙:**
      - aiBoxName, name, streamingUrl, building, floor, detail은 필수
      - aiBoxName은 A1147379 형식 또는 A1147379-1, A1147379-2 형식이어야 함
      - 해당 클라이언트에 대한 유효한 디바이스가 존재해야 함
      - 빈 라인이나 '#'으로 시작하는 주석 라인은 무시
      - 파일 확장자는 반드시 .csv여야 함
      """, responses = {
      @ApiResponse(responseCode = "200", description = "CSV 검증 완료", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseValidateCsvDto.class))),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (파일 형식 오류 등)"),
      @ApiResponse(responseCode = "401", description = "인증 실패"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (관리자 권한 필요)")
  })
  public ResponseValidateCsvDto validateCamerasCsv(
      HttpServletRequest request,
      @RequestPart(value = "file", required = true) MultipartFile file,
      @RequestParam(value = "clientId", required = true) UUID targetClientId) throws FireScoutError {

    // 관리자 권한 확인
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    // 파일 형식 검증
    if (file.isEmpty() || !file.getOriginalFilename().endsWith(".csv")) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    List<CameraValidationResult> validRows = new ArrayList<>();
    List<CameraValidationResult> invalidRows = new ArrayList<>();
    int lineNumber = 0;

    // CSV 파일 검증만 수행 (등록하지 않음)
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
      String line;
      while ((line = reader.readLine()) != null) {
        lineNumber++;

        // 빈 라인이나 주석 라인 스킵
        if (line.trim().isEmpty() || line.trim().startsWith("#")) {
          continue;
        }

        // CSV 라인 파싱 및 검증
        CameraValidationResult validationResult = validateCsvLine(line, lineNumber, targetClientId);

        if (validationResult.isValid()) {
          validRows.add(validationResult);
        } else {
          invalidRows.add(validationResult);
        }
      }
    } catch (Exception e) {
      log.error("Error processing CSV file: {}", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_08);
    }

    // Response 구성
    ResponseValidateCsvDto response = new ResponseValidateCsvDto();
    response.setValidRows(validRows);
    response.setInvalidRows(invalidRows);
    response.setTotalRows(validRows.size() + invalidRows.size());
    response.setValidCount(validRows.size());
    response.setInvalidCount(invalidRows.size());

    return response;
  }

  @PostMapping(value = "/admin/cameras/file/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional
  @Operation(summary = "CSV 파일을 통한 카메라 대량 등록 (검증 포함)", description = """
      CSV 파일을 업로드하여 여러 카메라를 한번에 등록합니다.
      각 행에 대한 검증을 수행하고, 유효한 행만 실제로 등록합니다.

      **처리 과정:**
      1. **검증 단계**: 모든 CSV 행을 검증하여 유효/무효 분류
      2. **등록 단계**: 유효한 행에 대해서만 카메라 등록 수행

      **CSV 파일 형식 (13개 필드):**
      ```
      aiBoxName,name,streamingUrl,description,building,floor,detail,ipAddress,port,networkUrl,resolution,frameRate,type
      ```

      **필드 설명:**
      - **aiBoxName** (필수): AI Box 이름 (예: A1147379, A1147379-1, A1147379-2)
      - **name** (필수): 카메라 이름
      - **streamingUrl** (필수): 스트리밍 RTSP URL
      - **description** (선택): 카메라 설명
      - **building** (필수): 빌딩명
      - **floor** (필수): 층수
      - **detail** (필수): 상세위치
      - **ipAddress** (선택): 카메라 IP 주소
      - **port** (선택): 포트 번호
      - **networkUrl** (선택): 네트워크 URL
      - **resolution** (선택): 해상도 (예: 1920x1080)
      - **frameRate** (선택): 프레임 수 (예: 30fps)
      - **type** (선택): 카메라 타입 (NORMAL, FISHEYE, DEWARPED_FISHEYE) - 기본값: NORMAL

      **응답 구조:**
      - **successfulCameras**: 성공적으로 등록된 카메라 목록
      - **validRows**: 검증을 통과한 행 정보
      - **invalidRows**: 검증에 실패한 행 정보 (오류 메시지 포함)
      - **totalRows**: 전체 처리된 행 수
      - **validCount**: 유효한 행 수
      - **invalidCount**: 무효한 행 수
      - **successCount**: 실제 등록된 카메라 수

      **CSV 예시:**
      ```csv
      # 카메라 정보 CSV 파일 예시
      A1147379,Camera01,rtsp://192.0.2.100/stream1,로비 카메라,A동,1층,메인 로비,192.0.2.100,554,rtsp://192.0.2.100:554/stream1,1920x1080,30fps,NORMAL
      A1147379-2,Camera02,rtsp://192.0.2.101/stream2,,B동,2층,복도,192.0.2.101,554,,1280x720,25fps,FISHEYE
      ```

      **검증 규칙:**
      - aiBoxName, name, streamingUrl, building, floor, detail은 필수
      - aiBoxName은 A1147379 형식 또는 A1147379-1, A1147379-2 형식이어야 함
      - 해당 클라이언트에 대한 유효한 디바이스가 존재해야 함
      - 빈 라인이나 '#'으로 시작하는 주석 라인은 무시
      - 파일 확장자는 반드시 .csv여야 함
      """, responses = {
      @ApiResponse(responseCode = "200", description = "카메라 대량 등록 처리 완료 (검증 결과 포함)", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseCreateAdminCameraBulkDto.class))),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (파일 형식 오류 등)"),
      @ApiResponse(responseCode = "401", description = "인증 실패"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (관리자 권한 필요)")
  })
  public ResponseCreateAdminCameraBulkDto createCamerasFromCsv(
      HttpServletRequest request,
      @RequestPart(value = "file", required = true) MultipartFile file,
      @RequestParam(value = "clientId", required = true) UUID targetClientId) throws FireScoutError {

    // 관리자 권한 확인
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    // 파일 형식 검증
    if (file.isEmpty() || !file.getOriginalFilename().endsWith(".csv")) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    List<CameraValidationResult> validRows = new ArrayList<>();
    List<CameraValidationResult> invalidRows = new ArrayList<>();
    List<Camera> validCameras = new ArrayList<>();
    int lineNumber = 0;

    // Phase 1: Validation
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
      String line;
      while ((line = reader.readLine()) != null) {
        lineNumber++;

        // 빈 라인이나 주석 라인 스킵
        if (line.trim().isEmpty() || line.trim().startsWith("#")) {
          continue;
        }

        // CSV 라인 파싱 및 검증
        CameraValidationResult validationResult = validateCsvLine(line, lineNumber, targetClientId);

        if (validationResult.isValid()) {
          validRows.add(validationResult);
          // 유효한 라인에 대해서만 Camera 객체 생성
          try {
            Camera camera = createCameraFromCsvLine(line, targetClientId);
            if (camera != null) {
              validCameras.add(camera);
            }
          } catch (Exception e) {
            // Camera 생성 중 오류가 발생하면 invalid로 처리
            log.error("Error creating camera from line {}: {}", lineNumber, e.getMessage());
            validRows.remove(validRows.size() - 1); // 방금 추가한 valid 항목 제거
            invalidRows.add(CameraValidationResult.invalid(lineNumber,
                validationResult.getCameraName(),
                validationResult.getDeviceId(),
                "Camera creation failed: " + e.getMessage()));
          }
        } else {
          invalidRows.add(validationResult);
        }
      }
    } catch (Exception e) {
      log.error("Error processing CSV file: {}", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_08);
    }

    // Phase 2: Registration (only for valid cameras)
    List<Camera> savedCameras = new ArrayList<>();
    List<ResultCreateAdminCameraDto> successfulCameras = new ArrayList<>();

    if (!validCameras.isEmpty()) {
      try {
        savedCameras = cameraService.createCameraBulk(validCameras);
        for (Camera camera : savedCameras) {
          ResultCreateAdminCameraDto result = new ResultCreateAdminCameraDto(camera);
          successfulCameras.add(result);
        }
      } catch (Exception e) {
        log.error("Error saving cameras in bulk: {}", e.getMessage());
        throw new FireScoutError(BaseResponseEnumCode.CODE_08);
      }
    }

    // Response 구성
    ResponseCreateAdminCameraBulkDto responses = new ResponseCreateAdminCameraBulkDto();
    responses.setSuccessfulCameras(successfulCameras);
    responses.setValidRows(validRows);
    responses.setInvalidRows(invalidRows);
    responses.setTotalRows(validRows.size() + invalidRows.size());
    responses.setValidCount(validRows.size());
    responses.setInvalidCount(invalidRows.size());
    responses.setSuccessCount(successfulCameras.size());

    return responses;
  }

  // CSV 데이터 추출을 위한 헬퍼 메소드들
  private String getStringFromData(String[] data, int index, String defaultValue) {
    if (data.length <= index || data[index] == null || data[index].trim().isEmpty()) {
      return defaultValue;
    }
    return data[index].trim();
  }

  private ClientAndDevice parseClientNameAndSelectDevice(String aiBoxName, UUID targetClientId) throws Exception {
    // 정규식으로 클라이언트 이름과 접미사 분리 (A1147379 또는 A13473627-1 형태)
    Pattern pattern = Pattern.compile("^([A-Z]\\d+)(?:-(\\d+))?$");
    Matcher matcher = pattern.matcher(aiBoxName);

    if (!matcher.matches()) {
      throw new Exception("잘못된 클라이언트 이름 형식입니다. 예: A1147379, A13473627-1, A13473627-2");
    }

    String baseName = matcher.group(1); // A1147379
    String suffix = matcher.group(2); // 1, 2, null

    // suffix가 없거나 "1"인 경우 모두 "-1"로 처리
    if (suffix == null || suffix.equals("1")) {
      suffix = "1";
    }
    
    // 찾을 디바이스 이름 생성
    String targetDeviceName = baseName + "-" + suffix; // 예: A06303612-1, A06303612-2
    log.info("CSV에서 요청한 디바이스 이름: {}, 찾을 디바이스 이름: {}", aiBoxName, targetDeviceName);

    // 클라이언트 이름으로 클라이언트 조회
    Client client = clientService.getClientByName(baseName);
    if (client == null) {
      throw new Exception("클라이언트를 찾을 수 없습니다: " + baseName);
    }
    
    // 파라미터로 받은 targetClientId와 실제 조회된 클라이언트의 ID가 일치하는지 확인
    if (!client.getId().equals(targetClientId)) {
      throw new Exception("클라이언트 정합성 오류: CSV의 클라이언트(" + baseName + ")와 요청 파라미터의 클라이언트 ID가 일치하지 않습니다");
    }

    // 해당 클라이언트의 디바이스 목록 조회
    List<Device> devices = deviceService.getDevicesByClientOrderByCreatedAt(client.getId());
    if (devices == null || devices.isEmpty()) {
      throw new Exception("클라이언트에 연결된 디바이스가 없습니다: " + baseName);
    }

    // 디바이스 이름으로 직접 매칭
    Device targetDevice = null;
    for (Device device : devices) {
      if (device.getName() != null && device.getName().equals(targetDeviceName)) {
        targetDevice = device;
        log.info("디바이스 매칭 성공: {}", device.getName());
        break;
      }
    }

    // 정확한 이름 매칭이 실패한 경우, suffix가 "1"이면 디바이스 이름이 baseName과 동일한 것도 찾기
    if (targetDevice == null && suffix.equals("1")) {
      for (Device device : devices) {
        if (device.getName() != null && 
            (device.getName().equals(baseName) || device.getName().equals(baseName + "-1"))) {
          targetDevice = device;
          log.info("디바이스 매칭 성공 (대체 이름): {}", device.getName());
          break;
        }
      }
    }

    if (targetDevice == null) {
      // 디바이스를 찾지 못한 경우, 사용 가능한 디바이스 목록 표시
      StringBuilder availableDevices = new StringBuilder();
      for (Device d : devices) {
        if (availableDevices.length() > 0) availableDevices.append(", ");
        availableDevices.append(d.getName());
      }
      throw new Exception("디바이스를 찾을 수 없습니다. 요청: " + targetDeviceName + 
                         ", 사용 가능: [" + availableDevices.toString() + "]");
    }

    return new ClientAndDevice(client, targetDevice);
  }

  private boolean isValidRtspUrl(String url) {
    if (url == null || url.trim().isEmpty()) {
      return false;
    }
    // RTSP URL 기본 형식 검증 (rtsp://)
    return url.toLowerCase().startsWith("rtsp://") && url.contains(":") && url.length() > 7;
  }

  private Integer getIntegerFromData(String[] data, int index) {
    try {
      if (data.length <= index || data[index] == null || data[index].trim().isEmpty()) {
        return null;
      }
      return Integer.parseInt(data[index].trim());
    } catch (NumberFormatException e) {
      log.warn("Invalid integer format at index {}: {}", index, data[index]);
      return null;
    }
  }

  private CameraValidationResult validateCsvLine(String line, int lineNumber, UUID targetClientId) {
    String[] fields = line.split(",", -1);
    CameraValidationResult result = new CameraValidationResult();
    result.setRowNumber(lineNumber);

    if (fields.length < 12) { // 12개는 필수, 13번째 type은 선택
      result.setValid(false);
      result.setErrorMessage("필드 개수가 부족합니다. 최소: 12개, 실제: " + fields.length + "개");
      return result;
    }

    List<String> errors = new ArrayList<>();

    // aiBoxName 검증 (필수)
    String aiBoxName = fields[0].trim();
    if (aiBoxName.isEmpty()) {
      errors.add("aiBoxName은 필수입니다");
    } else {
      try {
        ClientAndDevice clientAndDevice = parseClientNameAndSelectDevice(aiBoxName, targetClientId);
        result.setDeviceId(clientAndDevice.getDevice().getId().toString());
      } catch (Exception e) {
        errors.add("클라이언트 이름 또는 디바이스 선택 오류: " + e.getMessage());
      }
    }

    // name 검증 (필수)
    String name = fields[1].trim();
    if (name.isEmpty()) {
      errors.add("name은 필수입니다");
    }
    result.setCameraName(name);

    // streamingUrl 검증 (필수 + URL 형식)
    String streamingUrl = fields[2].trim();
    if (streamingUrl.isEmpty()) {
      errors.add("streamingUrl은 필수입니다");
    } else if (!isValidRtspUrl(streamingUrl)) {
      errors.add("잘못된 streamingUrl 형식입니다. RTSP URL이어야 합니다: " + streamingUrl);
    }

    // description (선택적)

    // building 검증 (필수)
    String building = fields[4].trim();
    if (building.isEmpty()) {
      errors.add("building은 필수입니다");
    }

    // floor 검증 (필수)
    String floor = fields[5].trim();
    if (floor.isEmpty()) {
      errors.add("floor는 필수입니다");
    }

    // detail 검증 (필수)
    String detail = fields[6].trim();
    if (detail.isEmpty()) {
      errors.add("detail은 필수입니다");
    }

    // ipAddress (선택적)

    // port 검증 (선택적)
    String port = fields[8].trim();
    if (!port.isEmpty()) {
      try {
        Integer portValue = Integer.parseInt(port);
        if (portValue < 1 || portValue > 65535) {
          errors.add("port는 1-65535 범위여야 합니다");
        }
      } catch (NumberFormatException e) {
        errors.add("잘못된 port 형식입니다: " + port);
      }
    }

    // networkUrl (선택적 + URL 형식 확인)
    String networkUrl = fields[9].trim();
    if (!networkUrl.isEmpty() && !isValidRtspUrl(networkUrl)) {
      errors.add("잘못된 networkUrl 형식입니다. RTSP URL이어야 합니다: " + networkUrl);
    }

    // networkUrl (선택적)

    // resolution (선택적)

    // frameRate (선택적)

    // type (선택적, 13번째 필드)
    if (fields.length >= 13) {
      String type = fields[12].trim();
      if (!type.isEmpty() && !type.equals("NORMAL") && !type.equals("FISHEYE") && !type.equals("DEWARPED_FISHEYE")) {
        errors.add("잘못된 카메라 타입입니다. NORMAL, FISHEYE, DEWARPED_FISHEYE 중 하나여야 합니다: " + type);
      }
    }

    if (errors.isEmpty()) {
      result.setValid(true);
    } else {
      result.setValid(false);
      result.setErrorMessage(String.join(", ", errors));
    }

    return result;
  }

  private Camera createCameraFromCsvLine(String line, UUID targetClientId) throws Exception {
    String[] data = line.split(",", -1);

    // clientName에서 client와 device 선택
    String clientName = data[0].trim();
    ClientAndDevice clientAndDevice = parseClientNameAndSelectDevice(clientName, targetClientId);
    UUID deviceId = clientAndDevice.getDevice().getId();

    // 필수 필드 추출
    String name = data[1].trim();
    String streamingUrl = data[2].trim();
    String description = getStringFromData(data, 3, "");

    // 위치 정보
    String building = data[4].trim();
    String floor = data[5].trim();
    String detail = data[6].trim();

    // 네트워크 정보
    String ipAddress = getStringFromData(data, 7, "");
    Integer port = getIntegerFromData(data, 8);
    String networkUrl = getStringFromData(data, 9, "");

    // 영상 정보
    String resolution = getStringFromData(data, 10, "");
    String frameRate = getStringFromData(data, 11, "");

    // Camera 객체 생성 및 설정
    Camera camera = new Camera();
    camera.setDevice(deviceService.getDeviceById(deviceId));
    camera.setName(name);
    camera.setDescription(description);

    // PositionInfo 설정
    PositionInfo positionInfo = new PositionInfo();
    positionInfo.setBuilding(building);
    positionInfo.setFloor(floor);
    positionInfo.setDetail(detail);
    camera.setPositionInfo(positionInfo);

    // NetworkInfo 설정
    NetworkInfo networkInfo = new NetworkInfo();
    networkInfo.setIpAddress(ipAddress);
    networkInfo.setPort(port);
    networkInfo.setUrl(networkUrl);
    camera.setNetworkInfo(networkInfo);

    // StreamingInfo 설정
    StreamingInfo streamingInfo = new StreamingInfo();
    streamingInfo.setUrl(streamingUrl);
    camera.setStreamingInfo(streamingInfo);

    // VideoInfo 설정
    VideoInfo videoInfo = new VideoInfo();
    videoInfo.setResolution(resolution);
    videoInfo.setFrameRate(frameRate);
    camera.setVideoInfo(videoInfo);

    // Type 설정 (13번째 필드, 선택적)
    if (data.length >= 13) {
      String typeStr = data[12].trim();
      if (!typeStr.isEmpty()) {
        try {
          CameraType type = CameraType.valueOf(typeStr);
          camera.setType(type);
        } catch (IllegalArgumentException e) {
          // 유효하지 않은 type인 경우 기본값 사용
          camera.setType(CameraType.NORMAL);
        }
      } else {
        camera.setType(CameraType.NORMAL);
      }
    } else {
      camera.setType(CameraType.NORMAL);
    }

    return camera;
  }

  @Deprecated
  @GetMapping("/admin/cameras/search")
  public ResponseGetAdminCameraListDto searchCameras(
      @Valid @ParameterObject RequestSearchAdminCameraDto dto,
      HttpServletRequest request,
      BindingResult bindingResult) throws FireScoutError {

    log.warn("This endpoint is deprecated. Use GET /admin/cameras with search parameters instead.");

    // 기존 DTO를 새로운 DTO로 변환
    RequestGetAdminCameraListDto newDto = new RequestGetAdminCameraListDto();
    newDto.setClientId(dto.getClientId());
    newDto.setDeviceId(null); // search에서는 deviceId를 사용하지 않음
    newDto.setName(dto.getName());
    newDto.setBuilding(dto.getBuilding());
    newDto.setFloor(dto.getFloor());
    newDto.setDetail(dto.getDetail());
    newDto.setPage(dto.getPage());
    newDto.setSize(dto.getSize());

    // 새로운 통합 메소드로 위임
    return getCameraList(newDto, request, bindingResult);
  }

  @PutMapping("/admin/cameras/demo-mode")
  @Operation(summary = "카메라 데모 모드 설정", description = """
      선택한 카메라들의 데모 모드를 일괄 설정합니다.

      **기능:**
      - 여러 카메라의 isDemoMode 플래그를 한 번에 업데이트
      - 데모 시연용 카메라 설정

      **요청 데이터:**
      - cameraIds: 업데이트할 카메라 ID 목록
      - isDemoMode: 설정할 데모 모드 상태 (true/false)

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "데모 모드 설정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseUpdateCameraDemoModeDto updateCameraDemoMode(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateCameraDemoModeDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    List<CameraDemoModeResult> results = new ArrayList<>();
    int updatedCount = 0;

    for (UUID cameraId : dto.getCameraIds()) {
      try {
        Camera camera = cameraService.getCameraDetail(cameraId);
        if (camera != null && !camera.getIsDeleted()) {
          camera.setIsDemoMode(dto.getIsDemoMode());
          camera.setUpdatedAt(java.time.LocalDateTime.now());
          Camera updatedCamera = cameraService.save(camera);

          results.add(new CameraDemoModeResult(
              updatedCamera.getId(),
              updatedCamera.getName(),
              updatedCamera.getStatus(),
              updatedCamera.getIsDemoMode()));
          updatedCount++;
        }
      } catch (Exception e) {
        log.error("Failed to update camera demo mode for ID: {}", cameraId, e);
      }
    }

    return new ResponseUpdateCameraDemoModeDto(updatedCount, results);
  }

  @GetMapping("/admin/cameras/demo-mode")
  @Operation(summary = "데모 모드 카메라 목록 조회", description = """
      지정된 조건에 따라 데모 모드가 활성화된 카메라를 조회합니다.

      **쿼리 파라미터 (우선순위 순):**
      1. deviceId (optional): 특정 디바이스의 데모 카메라만 조회
      2. clientId (optional): 특정 클라이언트의 모든 디바이스에서 데모 카메라 조회
      3. 파라미터 없음: 모든 활성 디바이스의 데모 카메라 조회

      **파라미터 처리 우선순위:**
      - deviceId가 있으면 clientId는 무시됩니다
      - deviceId와 clientId 모두 없으면 전체 조회

      **반환 정보:**
      - 데모 모드 카메라 목록
      - 각 카메라의 ID, 이름, 상태, 데모 모드 상태

      **필터링:**
      - isDemoMode가 true인 카메라만 조회
      - 삭제되지 않은 카메라와 디바이스만 포함
      - 비활성 카메라와 디바이스 제외

      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "데모 모드 카메라 조회 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (유효하지 않은 deviceId 또는 clientId)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
  })
  public ResponseGetDemoModeCamerasDto getDemoModeCameras(
      HttpServletRequest request,
      @ParameterObject RequestGetDemoModeCamerasDto requestDto) throws FireScoutError {

    UUID adminClientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(adminClientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID deviceId = requestDto.getDeviceId();
    UUID clientId = requestDto.getClientId();

    List<Camera> demoModeCameras;

    if (deviceId != null) {
      // 1순위: 특정 디바이스의 데모 카메라만 조회
      demoModeCameras = cameraService.getCamerasByDeviceAndDemoMode(deviceId, true);
    } else if (clientId != null) {
      // 2순위: 특정 클라이언트의 모든 디바이스에서 데모 카메라 조회
      demoModeCameras = cameraService.getCamerasByClientAndDemoMode(clientId, true);
    } else {
      // 3순위: 모든 데모 카메라 조회
      demoModeCameras = cameraService.getCamerasByDemoMode(true);
    }

    List<CameraDemoModeResult> results = new ArrayList<>();

    for (Camera camera : demoModeCameras) {
      if (!camera.getIsDeleted()) {
        results.add(new CameraDemoModeResult(
            camera.getId(),
            camera.getName(),
            camera.getStatus(),
            camera.getIsDemoMode()));
      }
    }

    return new ResponseGetDemoModeCamerasDto(results);
  }
}
