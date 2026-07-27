package com.alchera.indoor_fire.controller.external.camera;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.alchera.indoor_fire.config.DemoModeConfig;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.filter.RequestTimingContext;
import com.alchera.indoor_fire.dto.request.external.camera.RequestGetCameraListDto;
import com.alchera.indoor_fire.dto.request.external.camera.RequestRegisterCameraImageDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultCameraDto;
import com.alchera.indoor_fire.dto.response.external.camera.ResponseGetCameraDto;
import com.alchera.indoor_fire.dto.response.external.camera.ResponseGetCameraListDto;
import com.alchera.indoor_fire.dto.response.external.camera.ResponseRegisterCameraImageDto;
import com.alchera.indoor_fire.service.device.DeviceService;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.hitl.HitlService;
import com.alchera.indoor_fire.service.image.ImageService;
import com.alchera.indoor_fire.service.s3.SpecificS3Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.catalina.connector.ClientAbortException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.unit.DataSize;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@Slf4j
public class CameraController {

  private final CameraService cameraService;
  private final DeviceService deviceService;
  private final ImageService imageService;
  private final SpecificS3Service specificS3Service;
  private final HitlService hitlService;
  private final DemoModeConfig demoModeConfig;

  // multipart 한도와 동일한 값으로 업로드 크기 검증 선행에 사용 (FSIF-1411)
  @Value("${spring.servlet.multipart.max-file-size}")
  private DataSize maxUploadSize;

  public CameraController(
      CameraService cameraService,
      DeviceService deviceService,
      SpecificS3Service specificS3Service,
      ImageService imageService,
      HitlService hitlService,
      DemoModeConfig demoModeConfig) {
    this.cameraService = cameraService;
    this.deviceService = deviceService;
    this.specificS3Service = specificS3Service;
    this.imageService = imageService;
    this.hitlService = hitlService;
    this.demoModeConfig = demoModeConfig;
  }

  @GetMapping("/cameras/{id}")
  public ResponseGetCameraDto getCamera(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    Camera camera = cameraService.getCameraDetail(id);
    Client client = camera.getDevice().getClient();
    if (!client.getId().equals(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    ResponseGetCameraDto response = new ResponseGetCameraDto(camera);
    return response;
  }

  @GetMapping("/cameras")
  @Operation(summary = "카메라 목록 조회", description = """
      본인 client에 속한 카메라 목록을 페이지 단위로 반환합니다.

      **조회 모드:**
      1. **client 전체**: `accountId` 미지정 시 본인 client의 모든 카메라
      2. **device 단위**: `accountId`(=deviceId) 지정 시 해당 device의 카메라만
         - 본인 client에 속하지 않은 device 지정 시 403 (CODE_07)

      **페이지네이션:**
      - `page`: 페이지 번호 (0부터 시작)
      - `size`: 페이지 크기

      **정렬 (옵션):**
      - `sortBy`: 정렬 기준 필드. 허용값 `createdAt`, `name`(또는 별칭 `cameraName`). 미지정 시 `createdAt`
      - `sortDirection`: 정렬 방향. `ASC` 또는 `DESC`. 미지정 시 `DESC`
      - 페이지네이션 안정화를 위해 동순위 시 `id DESC`로 보조 정렬
      - 허용되지 않은 필드/방향 값 전달 시 400 (CODE_01)

      **반환:**
      - 카메라 목록 (기본 정보 + 위치/네트워크/스트리밍/비디오 정보)
      - 페이지 정보 (전체 개수, 페이지 수, 현재 page/size)

      **예시:**
      - `GET /cameras?page=0&size=20` — 본인 client 전체, 최근 등록순
      - `GET /cameras?page=0&size=20&sortBy=name&sortDirection=ASC` — 이름 오름차순
      - `GET /cameras?accountId=<deviceId>&page=0&size=20` — 특정 device 한정
      """)
  @ApiResponse(responseCode = "200", description = "카메라 목록 조회 성공")
  @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: 파라미터 에러, 허용되지 않은 sortBy/sortDirection)")
  @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_07: 본인 client에 속하지 않은 device 지정)")
  public ResponseGetCameraListDto getCameraList(@Valid @ParameterObject RequestGetCameraListDto dto,
      HttpServletRequest request,
      BindingResult bindingResult)
      throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID accountId = dto.getAccountId(); // accountId is now deviceId
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());

    if (accountId != null) {
      Device device = deviceService.getDeviceById(accountId);
      if (device == null || !device.getClient().getId().equals(clientId)) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
    }

    Page<Camera> camera = cameraService.getCamerasWithOptionalSearch(
        accountId,
        clientId,
        null, null, null, null,
        dto.getPage(),
        dto.getSize(),
        dto.getSortBy(),
        dto.getSortDirection());

    ResponseGetCameraListDto response = new ResponseGetCameraListDto();
    List<ResultCameraDto> result = new ArrayList<>();
    for (Camera cameraInfo : camera) {
      result.add(new ResultCameraDto(cameraInfo));
    }

    response.setCamera(result);

    response.setTotalPages(camera.getTotalPages());
    response.setTotalElements((int) camera.getTotalElements());
    response.setPage(camera.getNumber());
    response.setSize(camera.getSize());

    return response;
  }

  @PostMapping(value = "/cameras/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseRegisterCameraImageDto registerCameraImage(
      HttpServletRequest request,
      @Valid @RequestPart("uploadInfo") RequestRegisterCameraImageDto dto,
      @RequestPart(value = "image", required = true) MultipartFile image,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID cameraId = dto.getCameraId();
    byte[] imageData;

    // 크기 검증 선행: 본문을 메모리에 적재하기 전에 한도를 먼저 확인해 과대/빈 업로드를 빠르게 거절한다. (FSIF-1411)
    if (image.isEmpty() || image.getSize() > maxUploadSize.toBytes()) {
      log.warn("Rejected camera image upload - size={} bytes, limit={} bytes, cameraId={}",
          image.getSize(), maxUploadSize.toBytes(), cameraId);
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // 컨트롤러 진입 시각 기록. 구간별 소요 시간은 mark 로 적립되어
    // RequestTimingFilter 가 요청 종료 시 한 줄(total/recv/handler + 구간)로 출력한다.
    RequestTimingContext.handlerStart(request);

    try (InputStream inputStream = image.getInputStream()) {
      long t0 = System.currentTimeMillis();
      imageData = inputStream.readAllBytes();
      imageService.detectImageType(imageData);
      RequestTimingContext.mark(request, "read(" + imageData.length + "b)", System.currentTimeMillis() - t0);
    } catch (ClientAbortException | EOFException e) {
      // 슬로우/중단된 업로드: 클라이언트가 본문 전송을 끝내지 못하고 끊은 경우. 워커 스레드 장시간 점유의 신호. (FSIF-1411)
      log.warn("Aborted/slow camera image upload (client disconnected) - cameraId={}, reason={}",
          cameraId, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    } catch (IOException e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    } catch (FireScoutError e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    long tCam = System.currentTimeMillis();
    Camera camera = cameraService.getCameraDetail(cameraId);
    RequestTimingContext.mark(request, "camera", System.currentTimeMillis() - tCam);
    if (camera == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    UUID requestClientId = UUID.fromString(request.getAttribute("clientId").toString());
    UUID cameraClientId = camera.getDevice().getClient().getId();

    if (!requestClientId.equals(cameraClientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    long tS3 = System.currentTimeMillis();
    String fullFilePath = specificS3Service.uploadCurrentImage(imageData, camera);
    RequestTimingContext.mark(request, "s3", System.currentTimeMillis() - tS3);

    ResponseRegisterCameraImageDto response = new ResponseRegisterCameraImageDto();
    response.setImagePath(fullFilePath);

    Client client = camera.getDevice().getClient();
    Boolean isDemoMode = client.getIsDemoMode() != null ? client.getIsDemoMode() : false;
    Boolean isCameraDemoMode = camera.getIsDemoMode() != null ? camera.getIsDemoMode() : false;
    boolean shouldCreateDemoHitl = isDemoMode && isCameraDemoMode && !demoModeConfig.isHitlBypass();

    if (shouldCreateDemoHitl) {
      try {
        long tDemo = System.currentTimeMillis();
        String fullFilePathForHitl = specificS3Service.uploadHitlImage(imageData,
            camera);
        hitlService.saveHitlForDemo(camera, fullFilePathForHitl);
        RequestTimingContext.mark(request, "demoHitl", System.currentTimeMillis() - tDemo);

        log.info("Demo HITL created (hitlBypass=false) - Camera: {}, Image: {}",
            cameraId, fullFilePath);
      } catch (FireScoutError e) {
        log.error("Failed to create HITL for demo mode", e);
        throw e;
      }
    } else if (isDemoMode && demoModeConfig.isHitlBypass()) {
      log.info("Demo HITL bypassed (hitlBypass=true) - Camera: {}", cameraId);
    }

    return response;
  }
}
