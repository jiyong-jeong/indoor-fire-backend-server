package com.alchera.indoor_fire.service.event;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;

import com.alchera.indoor_fire.config.DemoModeConfig;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.entity.Hitl;
import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.entity.UserFirebaseTokens;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.database.types.Detection;
import com.alchera.indoor_fire.database.types.HitlStatus;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.notification.firebase.FirebasePushMessageDto;
import com.alchera.indoor_fire.dto.request.external.event.InferenceLoggingDataDto;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateEventDto;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateHitlEventDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.event.ResponseCreateEventByCameraDto;
import com.alchera.indoor_fire.dto.response.external.event.ResponseCreateEventDto;
import com.alchera.indoor_fire.dto.response.external.inferenece.InferenceResponse;
import com.alchera.indoor_fire.service.camera.CameraService;
import com.alchera.indoor_fire.service.firebase.FirebaseService;
import com.alchera.indoor_fire.service.hitl.HitlService;
import com.alchera.indoor_fire.service.image.ImageService;
import com.alchera.indoor_fire.service.inference.InferenceService;
import com.alchera.indoor_fire.service.inference_log.InferenceLogService;
import com.alchera.indoor_fire.service.s3.SpecificS3Service;
import com.alchera.indoor_fire.service.slack.SlackService;
import com.alchera.indoor_fire.service.user.UserService;
import com.alchera.indoor_fire.database.repository.HitlRepository;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class EventCreationService {

  private final EventService eventService;
  private final FirebaseService firebaseService;
  private final UserService userService;
  private final SpecificS3Service specificS3Service;
  private final ImageService imageService;
  private final CameraService cameraService;
  private final InferenceService inferenceService;
  private final InferenceLogService inferenceLogService;
  private final SlackService slackService;
  private final HitlService hitlService;
  private final HitlRepository hitlRepository;
  private final DemoModeConfig demoModeConfig;
  private final MeterRegistry meterRegistry;

  @Value("${fire.event.logo.path}")
  private String eventLogoPath;

  @Value("${fire.event.detection.min-area-percentage:0.4}")
  private double minAreaPercentage;

  private byte[] defaultEventImage;

  // 이벤트 요청(=추론 요청) 처리량 카운터. Prometheus 에는 event_request_total 로 노출되며
  // rate(event_request_total[5m]) 급락으로 처리량 장애를 탐지한다(FSIF-1456 알람 ②).
  private Counter eventRequestCounter;

  public EventCreationService(
      EventService eventService,
      FirebaseService firebaseService,
      UserService userService,
      SpecificS3Service specificS3Service,
      ImageService imageService,
      CameraService cameraService,
      InferenceService inferenceService,
      InferenceLogService inferenceLogService,
      SlackService slackService,
      HitlService hitlService,
      HitlRepository hitlRepository,
      DemoModeConfig demoModeConfig,
      MeterRegistry meterRegistry) {
    this.eventService = eventService;
    this.firebaseService = firebaseService;
    this.userService = userService;
    this.specificS3Service = specificS3Service;
    this.imageService = imageService;
    this.cameraService = cameraService;
    this.inferenceService = inferenceService;
    this.inferenceLogService = inferenceLogService;
    this.slackService = slackService;
    this.hitlService = hitlService;
    this.hitlRepository = hitlRepository;
    this.demoModeConfig = demoModeConfig;
    this.meterRegistry = meterRegistry;
  }

  @PostConstruct
  public void init() {
    if (meterRegistry != null) {
      eventRequestCounter = Counter.builder("event.request")
          .description("이벤트 생성(추론) 요청 수신 건수 — 처리량 급락 장애 탐지용 (FSIF-1456)")
          .register(meterRegistry);
    }
    try {
      defaultEventImage = Files.readAllBytes(Paths.get(eventLogoPath));
    } catch (IOException e) {
      log.error("Failed to read default fire event image: {}", e.getMessage());
    }
  }

  public ResponseCreateEventDto createEvent(RequestCreateEventDto dto, MultipartFile image) throws FireScoutError {
    // 0. inferenceId 생성 (추적용)
    String inferenceId = UUID.randomUUID().toString();
    log.warn("[EVENT_REQUEST] inferenceId={}", inferenceId);
    if (eventRequestCounter != null) {
      eventRequestCounter.increment();
    }

    // 1. 이미지 처리 및 검증
    byte[] imageData = processAndValidateImage(image);

    log.warn("[IMAGE_VALIDATION] inferenceId={}, image_size={}bytes", inferenceId, imageData.length);

    // 2. 카메라 검증
    Camera camera = validateCamera(dto.getCameraId());

    log.warn("[CAMERA_VALIDATION] inferenceId={}, cameraId={}", inferenceId, camera.getId());

    // 3. 검출 영역 크기 사전 확인 (추론 실행 전)
    if (!validateDetectionAreas(dto, imageData)) {
      log.warn("[AREA_FILTER] inferenceId={}, filtered={}", inferenceId, true);
      // 추론 로그만 생성하고 저장 (추론 미수행이므로 호출 시각 없음)
      InferenceLog inferenceLog = createInferenceLog(dto, null, camera, null, null);
      InferenceLog savedInferenceLog = saveInferenceLogOnly(inferenceLog);
      saveInferenceLogImage(imageData, savedInferenceLog, camera);
      log.warn("[DB_SAVE_FILTER] inferenceId={}", inferenceId);

      // 추론 없이 응답 반환 - 카메라 정보는 포함
      ResponseCreateEventDto response = new ResponseCreateEventDto();
      response.setCameraUUID(camera.getId());
      response.setCameraId(ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt()));
      response.setAccountId(camera.getDevice().getId());
      // inferenceResponse는 null로 유지 (추론을 수행하지 않았으므로)
      return response;
    }

    log.warn("[AREA_FILTER] inferenceId={}, filtered={}", inferenceId, false);

    // 4. 추론 실행 (검출 영역이 충분히 큰 경우에만)
    log.warn("[VLM_REQUEST] inferenceId={}, filtered={}", inferenceId, false);
    InferenceResponse inferenceResponse = null;
    // 추론 서버 호출 실측 구간: 연결 대기까지 포함한 실제 왕복 시간을 잡는다(성공/실패/bypass 모두).
    long vlmRequestStart = System.currentTimeMillis();
    long vlmRequestEnd = vlmRequestStart;
    try {
      inferenceResponse = performInference(camera.getDevice(), image);
      vlmRequestEnd = System.currentTimeMillis();
      if (inferenceResponse != null && inferenceResponse.getData() != null) {
        log.warn("[VLM_RESPONSE] inferenceId={}, fire_detected={}, process_time={}, vlm_round_trip_ms={}",
            inferenceId, inferenceResponse.getData().isFireDetected(), inferenceResponse.getData().getProcessTime(),
            vlmRequestEnd - vlmRequestStart);
      } else {
        log.warn("[VLM_RESPONSE] inferenceId={}, fire_detected=null, process_time=0.0 (VLM bypassed or failed), vlm_round_trip_ms={}",
            inferenceId, vlmRequestEnd - vlmRequestStart);
      }
    } catch (Exception e) {
      vlmRequestEnd = System.currentTimeMillis();
      log.error("[VLM_ERROR] inferenceId={}, error={}, vlm_round_trip_ms={}, will continue with null response",
          inferenceId, e.getMessage(), vlmRequestEnd - vlmRequestStart);
      inferenceResponse = null;
    }

    // 5. 추론 로그 생성
    InferenceLog inferenceLog = null;
    try {
      inferenceLog = createInferenceLog(dto, inferenceResponse, camera, vlmRequestStart, vlmRequestEnd);
      log.warn("InferenceLog Updated");
    } catch (Exception e) {
      log.error("[INFERENCE_LOG_CREATE_ERROR] inferenceId={}, error={}, creating minimal log", inferenceId,
          e.getMessage());
      // 최소한의 InferenceLog라도 생성하여 데이터 손실 방지
      inferenceLog = new InferenceLog();
      inferenceLog.setCameraUuid(dto.getCameraId().toString());
      inferenceLog.setCaptureStartTimestamp(System.currentTimeMillis());
    }

    // 6. 응답 객체 생성
    ResponseCreateEventDto response = new ResponseCreateEventDto(inferenceResponse);
    log.warn("Create Response DTO Updated");

    Client client = camera.getDevice().getClient();
    // FSIF-1466: auto_hitl_scheduler(HITL 서버) 폐기에 따라 SPECIAL_CARE 경유 HITL 라우팅을 비활성화한다.
    // customer_type 이 DB 에 SPECIAL_CARE 로 남아 있어도 GENERAL 로 동작시켜, 감지 건이 HITL 로만 쌓이다
    // 30초 후 자동 FALSE_ALARM 처리되어 실제 화재알림이 발생하지 않던 상황을 막는다.
    CustomerType customerType = CustomerType.GENERAL;
    boolean isDemoMode = client.getIsDemoMode() != null && client.getIsDemoMode();
    boolean shouldBypassHitl = isDemoMode && demoModeConfig.isHitlBypass();

    // FSIF-1495: 시운전(commissioning) 중에는 AI Box 이벤트의 앱 푸시를 억제한다.
    // 데모(시연) 모드가 시운전보다 우선순위가 높아, 데모 모드일 때는 시운전이어도 앱 푸시를 정상 발송한다.
    boolean suppressPushForCommissioning = shouldSuppressPushForCommissioning(client, isDemoMode);

    InferenceLog savedInferenceLog = null;

    // 데모모드에서 HITL bypass가 활성화되었거나, GENERAL 고객인 경우
    if (customerType == CustomerType.GENERAL || shouldBypassHitl) {
      if (shouldBypassHitl) {
        log.warn("Demo mode HITL bypass enabled - processing as GENERAL customer");
      }
      // 안전한 값 추출 (로깅 공통)
      boolean fireDetected = false;
      double processTime = 0.0;
      if (inferenceResponse != null && inferenceResponse.getData() != null) {
        fireDetected = inferenceResponse.getData().isFireDetected();
        processTime = inferenceResponse.getData().getProcessTime();
      }

      // 7-1. 1단계 게이트: 외부 YOLO 통과분 중 CLIP(fire_detected) 까지 통과했는가.
      // 미통과면 hitl/event 없이 inferenceLog 만 남긴다.
      if (!passedYoloClip(camera, dto, inferenceResponse)) {
        try {
          savedInferenceLog = saveInferenceLogOnly(inferenceLog);
          saveInferenceLogImage(imageData, savedInferenceLog, camera);
        } catch (Exception e) {
          log.error("[DB_SAVE_NO_EVENT_FAILED] inferenceId={}, error={}", inferenceId, e.getMessage());
          // 저장 실패해도 응답은 반환
        }
        log.warn("[DB_SAVE_NO_EVENT] inferenceId={}, fire_detected={}, process_time={}", inferenceId, fireDetected,
            processTime);
        return response;
      }

      // 7-2. yolo+clip 통과 → hitl 에 기록. event_threshold 미달이어도 '이번 주 탐지' 모수로 남긴다.
      // 데모(시연) 건은 리포트 집계 대상이 아니므로 hitl 을 남기지 않는다.
      Hitl passedHitl = null;
      try {
        savedInferenceLog = saveInferenceLogOnly(inferenceLog);
        String hitlImagePath = saveInferenceLogImage(imageData, savedInferenceLog, camera);
        if (!isDemoMode) {
          if (hitlImagePath != null) {
            hitlImagePath = hitlImagePath.substring(hitlImagePath.indexOf("/") + 1);
          }
          passedHitl = hitlService.saveHitl(savedInferenceLog, camera, hitlImagePath);
          savedInferenceLog.setHitlId(passedHitl.getId().toString());
          savedInferenceLog.setPassedHitl(true);
          inferenceLogService.saveInferenceLog(savedInferenceLog);
        }
      } catch (Exception e) {
        log.error("[DB_SAVE_HITL_FAILED] inferenceId={}, error={}", inferenceId, e.getMessage());
        // hitl 저장 실패해도 이후 이벤트 처리는 계속 시도
      }

      // 7-3. 2단계 게이트: 카메라 event_threshold 미달이면 hitl 만 남기고 종료(알림 없음).
      if (!passedEventThreshold(dto, inferenceLog, camera.getEventThreshold())) {
        log.warn("[DB_SAVE_HITL_ONLY] inferenceId={}, fire_detected={}, process_time={}", inferenceId, fireDetected,
            processTime);
        return response;
      }

      // 8. event_threshold 통과 → 이벤트 생성 및 이미지 저장
      Event event = createAndSaveEvent(dto.getCameraId(), imageData, true);
      response.setEvent(event);

      // 9. 알림 발송 — 시운전 모드(비데모)에서는 앱 푸시를 억제한다 (FSIF-1495).
      //    이벤트 레코드 생성·Slack 알림·조회 제한(FSIF-915 스냅샷)은 그대로 유지된다.
      if (suppressPushForCommissioning) {
        log.info("[COMMISSIONING_PUSH_SUPPRESSED] app push suppressed during commissioning. clientId={}, eventId={}",
            client.getId(), event.getId());
      } else {
        sendNotificationIfRequired(dto.getSendNotification(), event);
      }

      // 10. 추론 로그 + hitl 에 이벤트 연결
      savedInferenceLog = updateAndSaveInferenceLogWithEvent(
          savedInferenceLog != null ? savedInferenceLog : inferenceLog, event);
      if (passedHitl != null) {
        try {
          hitlService.linkEvent(passedHitl, event);
        } catch (Exception e) {
          log.error("[HITL_EVENT_LINK_FAILED] inferenceId={}, error={}", inferenceId, e.getMessage());
        }
      }

      log.warn("[DB_SAVE_EVENT] inferenceId={}, fire_detected={}, process_time={}", inferenceId, fireDetected,
          processTime);

      // 11. 자동 임계값 조정 (이벤트가 생성된 경우에만)
      // 데모(시연) 모드 이벤트는 실제 카메라 임계값을 흔들면 안 되므로 조정 대상에서 제외한다 (FSIF-1468)
      adjustThresholdIfEnabled(camera, isDemoMode);

      // 12. Slack 알림 발송 (AI 모델 감지)
      String presignedUrlPath = getPresignedUrlPath(event.getImagePath());
      sendSlackNotification(camera, inferenceLog, presignedUrlPath, false);
      return response;
    } else {
      // Special Care 고객인 경우
      // HITL 테이블의 row를 생성,
      // inferenceLog 테이블에 저장,
      log.warn("About to call shouldCreateEvent with threshold: {}", camera.getEventThreshold());
      if (shouldCreateEvent(camera, dto, inferenceResponse, inferenceLog,
          camera.getEventThreshold(), imageData, customerType)) {
        log.warn("InferenceLog is Not Contains Event");
        try {
          long t0 = System.currentTimeMillis();
          savedInferenceLog = saveInferenceLogOnly(inferenceLog);
          log.warn("[HITL_TIMING] inferenceId={}, step=save_inference_log, elapsed={}ms", inferenceId,
              System.currentTimeMillis() - t0);
          String imagePath = saveInferenceLogImage(imageData, savedInferenceLog, camera);
          imagePath = imagePath.substring(imagePath.indexOf("/") + 1);

          if (!client.getIsDemoMode()) {
            long tHitlRow = System.currentTimeMillis();
            Hitl savedHitl = hitlService.saveHitl(savedInferenceLog, camera, imagePath);
            log.warn("[DB_SAVE_HITL_ROW] inferenceId={}, hitlId={}, elapsed={}ms",
                inferenceId, savedHitl.getId(), System.currentTimeMillis() - tHitlRow);
            String hitlId = savedHitl.getId().toString();
            savedInferenceLog.setHitlId(hitlId);
            savedInferenceLog.setPassedHitl(true);
            long tHitlLink = System.currentTimeMillis();
            inferenceLogService.saveInferenceLog(savedInferenceLog);
            log.warn("[DB_SAVE_HITL_LINK] inferenceId={}, elapsed={}ms",
                inferenceId, System.currentTimeMillis() - tHitlLink);
          }

        } catch (Exception e) {
          log.error("[DB_SAVE_HITL_FAILED] inferenceId={}, error={}", inferenceId, e.getMessage());
          // HITL 저장 실패해도 응답은 반환
        }

        // 안전한 값 추출
        boolean fireDetected = false;
        double processTime = 0.0;
        if (inferenceResponse != null && inferenceResponse.getData() != null) {
          fireDetected = inferenceResponse.getData().isFireDetected();
          processTime = inferenceResponse.getData().getProcessTime();
        }
        log.warn("[DB_SAVE_HITL] inferenceId={}, fire_detected={}, process_time={}", inferenceId, fireDetected,
            processTime);

        return response;
      } else {
        // fire_detected가 false인 경우에도 InferenceLog는 저장
        try {
          savedInferenceLog = saveInferenceLogOnly(inferenceLog);
          saveInferenceLogImage(imageData, savedInferenceLog, camera);
        } catch (Exception e) {
          log.error("[DB_SAVE_SPECIAL_NO_FIRE_FAILED] inferenceId={}, error={}", inferenceId, e.getMessage());
          // 저장 실패해도 응답은 반환
        }

        // 안전한 값 추출
        boolean fireDetected = false;
        double processTime = 0.0;
        if (inferenceResponse != null && inferenceResponse.getData() != null) {
          fireDetected = inferenceResponse.getData().isFireDetected();
          processTime = inferenceResponse.getData().getProcessTime();
        }
        log.warn("[DB_SAVE_SPECIAL_NO_FIRE] inferenceId={}, fire_detected={}, process_time={}", inferenceId,
            fireDetected, processTime);

        return response;
      }
    }
  }

  public ResponseCreateEventByCameraDto createEventByCamera(UUID cameraId) throws FireScoutError {
    // 1. 카메라 검증
    Camera camera = validateCamera(cameraId);

    // 2. S3에서 현재 이미지 가져오기
    byte[] imageData = getCurrentCameraImage(camera);

    // 3. 이벤트 생성
    Event event = eventService.createEvent(cameraId, true);

    // 4. 이미지 저장
    String imagePath = saveEventImage(imageData, event);
    event.setImagePath(imagePath);

    Event updatedEvent = eventService.updateEvent(event);

    // 5. 응답 생성
    ResponseCreateEventByCameraDto response = new ResponseCreateEventByCameraDto();
    response.setEvent(updatedEvent);

    // 6. 알림 발송
    sendNotificationForEvent(updatedEvent);

    return response;
  }

  public ResponseCreateEventDto createHitlEvent(RequestCreateHitlEventDto dto, MultipartFile image)
      throws FireScoutError {
    String hitlId = dto.getHitlId().toString();

    // 1. 이미지 처리 및 검증
    byte[] imageData = processAndValidateImage(image);

    Hitl hitl = hitlService.getHitlById(dto.getHitlId());
    Camera camera = hitl.getCamera();
    // HITL 경로는 데모 플래그 기록 대상에서 제외 (FSIF-1482)
    Event event = createAndSaveEvent(camera.getId(), imageData, false);
    sendNotificationIfRequired(dto.getSendNotification(), event);
    hitl.setEvent(event);
    hitl.setProcessedAt(LocalDateTime.now());
    hitlRepository.save(hitl);

    log.warn("[HITL_EVENT_CREATED] hitlId={}, eventId={}, cameraId={}", hitlId, event.getId(), camera.getId());
    String eventId = event.getId().toString();
    String presignedUrlPath = getPresignedUrlPath(event.getImagePath());

    // 4. 응답 객체 생성
    ResponseCreateEventDto response = new ResponseCreateEventDto();
    response.setEvent(event);
    response.setCameraUUID(camera.getId());
    response.setCameraId(ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt()));
    response.setAccountId(camera.getDevice().getId());

    boolean isDemoMode = camera.getDevice().getClient().getIsDemoMode() != null
        && camera.getDevice().getClient().getIsDemoMode();

    if (isDemoMode) {
      sendSlackNotification(camera, null, presignedUrlPath, true);
      return response;
    }

    List<InferenceLog> inferenceLogs = inferenceLogService.getInferenceLogsByHitlId(hitlId);
    sendSlackNotification(camera, inferenceLogs.isEmpty() ? null : inferenceLogs.get(0), presignedUrlPath, true);

    if (!inferenceLogs.isEmpty()) {
      inferenceLogService.saveAllWithEventId(inferenceLogs, eventId);
    }
    return response;
  }

  private byte[] processAndValidateImage(MultipartFile image) throws FireScoutError {
    long t0 = System.currentTimeMillis();
    try (InputStream inputStream = image.getInputStream()) {
      byte[] imageData = inputStream.readAllBytes();
      log.warn("[IMAGE_READ] size={}bytes, elapsed={}ms", imageData.length, System.currentTimeMillis() - t0);
      imageService.detectImageType(imageData);
      return imageData;
    } catch (IOException | FireScoutError e) {
      log.error("[IMAGE_READ_FAILED] elapsed={}ms, error={}", System.currentTimeMillis() - t0, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
  }

  private Camera validateCamera(UUID cameraId) throws FireScoutError {
    Camera camera = cameraService.getCameraDetail(cameraId);
    if (camera == null || !camera.getIsActive()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
    return camera;
  }

  private InferenceResponse performInference(Device device, MultipartFile image) throws FireScoutError {
    Boolean byPassVlm = device.getIsVlmBypass() == null ? true : device.getIsVlmBypass();

    if (byPassVlm) {
      return null;
    }

    try {
      return inferenceService.isFireDetected(image);
    } catch (FireScoutError e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  private InferenceLog createInferenceLog(RequestCreateEventDto dto, InferenceResponse inferenceResponse,
      Camera camera, Long inferenceRequestStart, Long inferenceRequestEnd) {
    InferenceLog inferenceLog = new InferenceLog();

    if (dto.getInferenceLoggingData() != null) {
      mapInferenceLoggingData(inferenceLog, dto.getInferenceLoggingData(), dto.getCameraId());
      inferenceLog.setAlarmThreshold(camera.getEventThreshold());

      if (inferenceResponse != null && inferenceResponse.getData() != null) {
        mapInferenceResponseData(inferenceLog, inferenceResponse);
      }

      // 백엔드가 측정한 추론 서버 왕복 구간으로 기록한다(AI-Box logData 값보다 우선).
      // 추론을 수행하지 않은 경로(area filter 등)에서는 null 이 들어와 덮어쓰지 않는다.
      if (inferenceRequestStart != null) {
        inferenceLog.setInferenceRequestStartTimestamp(inferenceRequestStart);
      }
      if (inferenceRequestEnd != null) {
        inferenceLog.setInferenceRequestEndTimestamp(inferenceRequestEnd);
      }
    } else {
      inferenceLog.setCaptureStartTimestamp(System.currentTimeMillis());
    }

    // 클라이언트의 isCommissioningMode 적용
    Client client = camera.getDevice().getClient();
    inferenceLog.setIsCommissioningMode(client.getIsCommissioningMode());

    return inferenceLog;
  }

  private void mapInferenceLoggingData(InferenceLog inferenceLog, InferenceLoggingDataDto logData, UUID cameraId) {
    inferenceLog.setCameraUuid(logData.getCameraUuid() != null ? logData.getCameraUuid() : cameraId.toString());
    inferenceLog.setRtspUrl(logData.getRtspUrl());
    inferenceLog.setCaptureStartTimestamp(logData.getCaptureStartTimestamp());
    inferenceLog.setCaptureEndTimestamp(logData.getCaptureEndTimestamp());
    inferenceLog.setQueueStartTimestamp(logData.getQueueStartTimestamp());
    inferenceLog.setQueueEndTimestamp(logData.getQueueEndTimestamp());
    inferenceLog.setConsumeStartTimestamp(logData.getConsumeStartTimestamp());
    inferenceLog.setConsumeEndTimestamp(logData.getConsumeEndTimestamp());
    inferenceLog.setInferenceRequestStartTimestamp(logData.getInferenceRequestStartTimestamp());
    inferenceLog.setInferenceRequestEndTimestamp(logData.getInferenceRequestEndTimestamp());
    inferenceLog.setDetectionQueueTaskId(logData.getDetectionQueueTaskId());
    inferenceLog.setDetectionQueueStartTimestamp(logData.getDetectionQueueStartTimestamp());
    inferenceLog.setDetectionQueueEndTimestamp(logData.getDetectionQueueEndTimestamp());
    inferenceLog.setFireAndSmokeDetectionStartTimestamp(logData.getFireAndSmokeDetectionStartTimestamp());
    inferenceLog.setFireAndSmokeDetectionEndTimestamp(logData.getFireAndSmokeDetectionEndTimestamp());
    inferenceLog.setAnonymizationHumanStartTimestamp(logData.getAnonymizationHumanStartTimestamp());
    inferenceLog.setAnonymizationHumanEndTimestamp(logData.getAnonymizationHumanEndTimestamp());
    inferenceLog.setAnonymizationPlateStartTimestamp(logData.getAnonymizationPlateStartTimestamp());
    inferenceLog.setAnonymizationPlateEndTimestamp(logData.getAnonymizationPlateEndTimestamp());
    inferenceLog.setAnonymizationBlurStartTimestamp(logData.getAnonymizationBlurStartTimestamp());
    inferenceLog.setAnonymizationBlurEndTimestamp(logData.getAnonymizationBlurEndTimestamp());
    inferenceLog.setEventRequestStartTimestamp(logData.getEventRequestStartTimestamp());
    inferenceLog.setFireConfidenceAiBox(logData.getFireConfidenceAiBox());
    inferenceLog.setSmokeConfidenceAiBox(logData.getSmokeConfidenceAiBox());
    inferenceLog.setPersonConfidenceAiBox(logData.getPersonConfidenceAiBox());
    inferenceLog.setPlateConfidenceAiBox(logData.getPlateConfidenceAiBox());
    inferenceLog.setFireDetectionsAiBox(logData.getFireDetections());
    inferenceLog.setSmokeDetectionsAiBox(logData.getSmokeDetections());
    inferenceLog.setPersonDetectionsAiBox(logData.getPersonDetections());
    inferenceLog.setPlateDetectionsAiBox(logData.getPlateDetections());
  }

  private void mapInferenceResponseData(InferenceLog inferenceLog, InferenceResponse inferenceResponse) {
    if (inferenceResponse.getData().getActualConfidence() > 0) {
      inferenceLog.setConfidenceVlm(inferenceResponse.getData().getActualConfidence());
    } else {
      inferenceLog.setConfidenceVlm(inferenceResponse.getData().getConfidence());
    }
    inferenceLog.setDescriptionVlm(inferenceResponse.getData().getRawResponse());
    inferenceLog.setProcessTimeVlm(inferenceResponse.getData().getProcessTime());
    inferenceLog.setFireDetected(inferenceResponse.getData().isFireDetected());
  }

  private String saveInferenceLogImage(byte[] imageData, InferenceLog inferenceLog, Camera camera)
      throws FireScoutError {
    if (inferenceLog.getId() != null) {
      long t0 = System.currentTimeMillis();
      try {
        String path = specificS3Service.uploadInferenceLogImage(imageData, inferenceLog, camera);
        log.warn("[S3_INFERENCE_LOG_IMAGE] inferenceLogId={}, elapsed={}ms, path={}",
            inferenceLog.getId(), System.currentTimeMillis() - t0, path);
        return path;
      } catch (Exception e) {
        log.error("[S3_INFERENCE_LOG_IMAGE_FAILED] inferenceLogId={}, elapsed={}ms, error={}",
            inferenceLog.getId(), System.currentTimeMillis() - t0, e.getMessage());
        throw new FireScoutError(BaseResponseEnumCode.CODE_10);
      }
    }

    return null;
  }

  // 감지 토글 미설정(null)은 활성으로 간주 — 마이그레이션 DEFAULT true 와 일관.
  static boolean isDetectionEnabled(Camera camera) {
    return camera == null || camera.getIsInference() == null || camera.getIsInference();
  }

  // FSIF-1495: 시운전 모드 앱 푸시 억제 판정.
  // client.is_commissioning_mode(현재값)가 true 면 억제하되, 데모(시연) 모드는 시운전보다
  // 우선순위가 높으므로 데모 모드일 때는 억제하지 않는다.
  static boolean shouldSuppressPushForCommissioning(Client client, boolean isDemoMode) {
    if (isDemoMode) {
      return false;
    }
    return client != null && Boolean.TRUE.equals(client.getIsCommissioningMode());
  }

  // 1단계 게이트(yolo+clip 통과) — hitl 기록 대상 판정.
  // 외부 AI Box(YOLO)를 통과한 건만 API 로 들어오므로, 서버는 CLIP(fire_detected) 통과 여부만 본다.
  // event_threshold 비교는 2단계(passedEventThreshold)로 분리했다.
  // 감지 토글 off 카메라는 서버가 최종 방어선으로 hitl·event 를 모두 차단한다(FSIF-1469).
  private boolean passedYoloClip(Camera camera, RequestCreateEventDto dto, InferenceResponse inferenceResponse) {
    if (!isDetectionEnabled(camera)) {
      return false;
    }
    boolean fireDetected = inferenceResponse != null && inferenceResponse.getData() != null
        && inferenceResponse.getData().isFireDetected();
    if (dto.getInferenceLoggingData() != null &&
        dto.getInferenceLoggingData().getFireConfidenceAiBox() != null &&
        dto.getInferenceLoggingData().getSmokeConfidenceAiBox() != null) {
      return fireDetected;
    } else if (dto.getByPassInference() != null && dto.getByPassInference() == false) {
      return fireDetected;
    } else if (dto.getByPassInference() != null && dto.getByPassInference() == true) {
      return true;
    }
    return false;
  }

  // 2단계 게이트(event_threshold 통과) — event 승격 판정.
  // ai_box confidence 가 없으면(bypass 등) 비교 불가로 보고 통과 처리한다.
  // passedYoloClip && passedEventThreshold 는 기존 shouldCreateEvent 와 동치이다.
  private boolean passedEventThreshold(RequestCreateEventDto dto, InferenceLog inferenceLog, Double eventThreshold) {
    if (dto.getInferenceLoggingData() != null &&
        dto.getInferenceLoggingData().getFireConfidenceAiBox() != null &&
        dto.getInferenceLoggingData().getSmokeConfidenceAiBox() != null) {
      return inferenceLog.getFireConfidenceAiBox() >= eventThreshold ||
          inferenceLog.getSmokeConfidenceAiBox() >= eventThreshold;
    }
    return true;
  }

  private boolean shouldCreateEvent(Camera camera, RequestCreateEventDto dto, InferenceResponse inferenceResponse,
      InferenceLog inferenceLog, Double detectorThreshold, byte[] imageData, CustomerType customerType) {
    // 카메라별 감지 토글이 off 면 AI Box 동기화 제외가 반영되기 전(sync gap)이라도
    // 서버가 최종 방어선으로 이벤트·푸시·Slack 생성을 차단한다. inferenceLog 는 관측용으로 계속 남긴다. (FSIF-1469)
    if (!isDetectionEnabled(camera)) {
      return false;
    }
    if (dto.getInferenceLoggingData() != null &&
        dto.getInferenceLoggingData().getFireConfidenceAiBox() != null &&
        dto.getInferenceLoggingData().getSmokeConfidenceAiBox() != null) {
      // GENERAL 이벤트 생성과 SPECIAL_CARE HITL 진입 모두에 동일한 event_threshold 가드 적용.
      // 이전에는 SPECIAL_CARE 분기에서 threshold 비교가 제외되어 카메라 event_threshold 설정이
      // 무시되고 AI Box 가 fire_detected=true 만 보내면 HITL 로 넘어가는 버그가 있었음.
      return inferenceResponse != null && inferenceResponse.getData() != null &&
          inferenceResponse.getData().isFireDetected() &&
          (inferenceLog.getFireConfidenceAiBox() >= detectorThreshold ||
              inferenceLog.getSmokeConfidenceAiBox() >= detectorThreshold);
    } else if (dto.getByPassInference() != null && dto.getByPassInference() == false) {
      return inferenceResponse != null && inferenceResponse.getData() != null
          && inferenceResponse.getData().isFireDetected();
    } else if (dto.getByPassInference() != null && dto.getByPassInference() == true) {
      return true;
    }
    return false;
  }

  private InferenceLog saveInferenceLogOnly(InferenceLog inferenceLog) throws FireScoutError {
    InferenceLog updatedInferenceLog = null;
    long t0 = System.currentTimeMillis();
    try {
      inferenceLog.setEventRequestEndTimestamp(System.currentTimeMillis());
      updatedInferenceLog = inferenceLogService.saveInferenceLog(inferenceLog);
      log.warn("[DB_SAVE_INFERENCE_LOG] inferenceLogId={}, elapsed={}ms",
          inferenceLog.getId(), System.currentTimeMillis() - t0);
    } catch (Exception e) {
      log.error("[DB_SAVE_INFERENCE_LOG_FAILED] elapsed={}ms, error={}",
          System.currentTimeMillis() - t0, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    if (updatedInferenceLog == null) {
      log.error("Failed to save inference log, this error will not stop the event creation");
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    return updatedInferenceLog;
  }

  private Event createAndSaveEvent(UUID cameraId, byte[] imageData, boolean recordDemoMode) throws FireScoutError {
    Event event = eventService.createEvent(cameraId, recordDemoMode);

    // 클라이언트의 isFireAlertEnabled 확인
    Camera camera = cameraService.getCameraDetail(cameraId);
    Client client = camera.getDevice().getClient();

    // isFireAlertEnabled가 false면 event를 노출하지 않음
    if (!client.getIsFireAlertEnabled()) {
      event.setIsVisible(false);
      log.info("Event created but not visible due to client fire alert disabled. ClientId: {}", client.getId());
    }

    String imagePath = saveEventImage(imageData, event);
    event.setImagePath(imagePath);
    Event updatedEvent = eventService.updateEvent(event);
    return updatedEvent;
  }

  public String getPresignedUrlPath(String imagePath) throws FireScoutError {
    long t0 = System.currentTimeMillis();
    try {
      String result = specificS3Service.generatePresignedImageUrlPath(imagePath);
      log.warn("[S3_PRESIGNED_URL] elapsed={}ms", System.currentTimeMillis() - t0);
      return result;
    } catch (Exception e) {
      log.error("[S3_PRESIGNED_URL_FAILED] elapsed={}ms, error={}",
          System.currentTimeMillis() - t0, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  private String saveEventImage(byte[] imageData, Event event) throws FireScoutError {
    long t0 = System.currentTimeMillis();
    try {
      String imagePath = specificS3Service.uploadEventImage(imageData, event);
      log.warn("[S3_EVENT_IMAGE] eventId={}, elapsed={}ms, path={}",
          event.getId(), System.currentTimeMillis() - t0, imagePath);
      return imagePath;
    } catch (Exception e) {
      log.error("[S3_EVENT_IMAGE_FAILED] eventId={}, elapsed={}ms, error={}",
          event.getId(), System.currentTimeMillis() - t0, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  private void sendNotificationIfRequired(Boolean sendNotification, Event event) throws FireScoutError {
    if (sendNotification) {
      sendNotificationForEvent(event);
    }
  }

  private void sendNotificationForEvent(Event event) throws FireScoutError {
    Device device = event.getCamera().getDevice();
    Client client = device.getClient();
    UUID clientId = client.getId();

    // isFireAlertEnabled가 false면 알림을 보내지 않음
    if (!client.getIsFireAlertEnabled()) {
      log.info("Notification skipped due to client fire alert disabled. ClientId: {}", clientId);
      return;
    }

    List<User> users = userService.getUsers(clientId);

    FirebasePushMessageDto message = new FirebasePushMessageDto();
    message.setEventId(event.getId());
    message.setPositionInfo(event.getCamera().getPositionInfo());

    long t0 = System.currentTimeMillis();
    int tokenCount = 0;
    for (User user : users) {
      List<UserFirebaseTokens> tokens = firebaseService.getUserToken(user.getId());
      for (UserFirebaseTokens token : tokens) {
        tokenCount++;
        try {
          firebaseService.sendMessage(token.getToken(), message.getTitle(),
              message.getBody(), message.getData(), token.getDeviceType());
          log.info("Send message to id {}", token.getId());
          firebaseService.updateLastUsedAt(token.getId());
        } catch (Exception e) {
          log.error("Failed to send message to id {}", token.getId());
          firebaseService.deleteToken(token.getId());
        }
      }
    }
    log.warn("[FIREBASE_PUSH] eventId={}, userCount={}, tokenCount={}, elapsed={}ms",
        event.getId(), users.size(), tokenCount, System.currentTimeMillis() - t0);
  }

  private InferenceLog updateAndSaveInferenceLogWithEvent(InferenceLog inferenceLog, Event event) {
    InferenceLog updatedInferenceLog = null;
    long t0 = System.currentTimeMillis();
    try {
      if (inferenceLog != null) {
        inferenceLog.setEventId(event.getId().toString());
        inferenceLog.setEventRequestEndTimestamp(System.currentTimeMillis());
        updatedInferenceLog = inferenceLogService.saveInferenceLog(inferenceLog);
        log.warn("[DB_SAVE_INFERENCE_LOG_WITH_EVENT] inferenceLogId={}, eventId={}, elapsed={}ms",
            inferenceLog.getId(), event.getId(), System.currentTimeMillis() - t0);
      }
    } catch (Exception e) {
      log.error("Failed to save inference log with event ID: {} and This error will not stop the event creation",
          event.getId());
    }

    return updatedInferenceLog;
  }

  private void sendSlackNotification(Camera camera, InferenceLog inferenceLog, String presignedUrlPath,
      boolean isHitlEvent)
      throws FireScoutError {
    try {
      // inferenceLog가 null일 경우를 처리
      Double fireConfidence = 0.0;
      Double smokeConfidence = 0.0;
      String vlmDescription = "";
      Double vlmConfidence = 0.0;
      Long captureTimestamp = System.currentTimeMillis();

      if (inferenceLog != null) {
        fireConfidence = inferenceLog.getFireConfidenceAiBox() != null ? inferenceLog.getFireConfidenceAiBox() : 0.0;
        smokeConfidence = inferenceLog.getSmokeConfidenceAiBox() != null ? inferenceLog.getSmokeConfidenceAiBox() : 0.0;
        vlmDescription = inferenceLog.getDescriptionVlm() != null ? inferenceLog.getDescriptionVlm() : "";
        vlmConfidence = inferenceLog.getConfidenceVlm() != null ? inferenceLog.getConfidenceVlm() : 0.0;
        captureTimestamp = inferenceLog.getCaptureStartTimestamp() != null ? inferenceLog.getCaptureStartTimestamp()
            : System.currentTimeMillis();
      }

      long t0 = System.currentTimeMillis();
      slackService.sendFireDetectionRichAlert(
          camera.getDevice().getClient().getName() != null ? camera.getDevice().getClient().getName() : "",
          camera.getDevice().getClient().getDescription() != null
              ? camera.getDevice().getClient().getDescription()
              : "",
          camera.getDevice().getClient().getId() != null ? camera.getDevice().getClient().getId().toString() : "",
          camera.getName() != null ? camera.getName() : "",
          camera.getId() != null ? camera.getId().toString() : "",
          fireConfidence,
          smokeConfidence,
          vlmDescription,
          vlmConfidence,
          LocalDateTime.ofInstant(
              Instant.ofEpochMilli(captureTimestamp),
              ZoneId.systemDefault()),
          presignedUrlPath != null ? presignedUrlPath : "",
          isBetaClient(camera.getDevice().getClient()),
          isHitlEvent,
          isDemoClient(camera.getDevice().getClient()));
      log.warn("[SLACK_NOTIFY] cameraId={}, isHitlEvent={}, elapsed={}ms",
          camera.getId(), isHitlEvent, System.currentTimeMillis() - t0);
    } catch (Exception e) {
      log.error("[SLACK_NOTIFY_FAILED] cameraId={}, error={}", camera.getId(), e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  // Overloaded method for backward compatibility
  private void sendSlackNotification(Camera camera, InferenceLog inferenceLog, String presignedUrlPath)
      throws FireScoutError {
    sendSlackNotification(camera, inferenceLog, presignedUrlPath, false);
  }

  private byte[] getCurrentCameraImage(Camera camera) throws FireScoutError {
    try {
      byte[] imageData = specificS3Service.getCurrentImage(camera);
      if (imageData == null)
        imageData = getCurrentCameraImageLegacy(camera);

      if (imageData == null) {
        log.error("Failed to get image from S3");
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      return imageData;
    } catch (Exception e) {
      log.error("Failed to get image from S3: {}", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  private byte[] getCurrentCameraImageLegacy(Camera camera) throws FireScoutError {
    try {
      byte[] imageData = specificS3Service.getCurrentImageLegacy(camera);
      if (imageData == null) {
        log.error("Failed to get image from S3");
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      return imageData;
    } catch (Exception e) {
      log.error("Failed to get image from S3: {}", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  private boolean isBetaClient(Client client) {
    return client.getIsCommissioningMode();
  }

  private boolean isDemoClient(Client client) {
    return client.getIsDemoMode() != null && client.getIsDemoMode();
  }

  private int[] getImageDimensions(byte[] imageData) {
    // 폭·높이만 필요하므로 헤더만 읽는다. ImageIO.read 는 전체 픽셀을 디코딩해
    // 프레임마다 수 MB 라스터 + 네이티브 디코더 메모리를 잡아 RSS 누적의 원인이 됐다. (FSIF-1443)
    try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(imageData))) {
      if (iis != null) {
        Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
        if (readers.hasNext()) {
          ImageReader reader = readers.next();
          try {
            reader.setInput(iis);
            return new int[] { reader.getWidth(0), reader.getHeight(0) };
          } finally {
            reader.dispose();
          }
        }
      }
    } catch (IOException e) {
      log.error("Failed to read image dimensions: {}", e.getMessage());
    }
    // 기본값 반환 (Full HD)
    return new int[] { 1920, 1080 };
  }

  private double calculateLargestDetectionAreaPercentage(List<Detection> detections, double imageWidth,
      double imageHeight) {
    if (detections == null || detections.isEmpty()) {
      return 0.0;
    }

    double largestDetectionArea = 0.0;

    for (Detection detection : detections) {
      if (detection != null && detection.getX1() != null && detection.getY1() != null &&
          detection.getX2() != null && detection.getY2() != null) {
        double detectionWidth = Math.abs(detection.getX2() - detection.getX1());
        double detectionHeight = Math.abs(detection.getY2() - detection.getY1());
        double detectionArea = detectionWidth * detectionHeight;
        if (detectionArea > largestDetectionArea) {
          largestDetectionArea = detectionArea;
        }
      }
    }

    double imageArea = imageWidth * imageHeight;
    return (largestDetectionArea / imageArea) * 100.0;
  }

  private boolean validateDetectionAreas(RequestCreateEventDto dto, byte[] imageData) {
    if (dto.getInferenceLoggingData() == null || imageData == null) {
      return true; // 검증할 데이터가 없으면 통과
    }

    List<Detection> fireDetections = dto.getInferenceLoggingData().getFireDetections();
    List<Detection> smokeDetections = dto.getInferenceLoggingData().getSmokeDetections();

    // 실제 이미지 크기 가져오기
    int[] dimensions = getImageDimensions(imageData);
    double imageWidth = dimensions[0];
    double imageHeight = dimensions[1];

    List<Detection> allDetections = new ArrayList<>();
    if (fireDetections != null) {
      allDetections.addAll(fireDetections);
    }
    if (smokeDetections != null) {
      allDetections.addAll(smokeDetections);
    }

    // 가장 큰 검출 영역이 너무 작은 경우 false 반환
    if (!allDetections.isEmpty()) {
      double largestAreaPercentage = calculateLargestDetectionAreaPercentage(allDetections, imageWidth, imageHeight);
      if (largestAreaPercentage <= minAreaPercentage) {
        log.info("Largest detection area is too small ({}% of image area, threshold: {}%).",
            String.format("%.2f", largestAreaPercentage), minAreaPercentage);
        return false;
      }
    }

    return true;
  }

  /**
   * 자동 임계값 조정 기능이 활성화된 카메라의 event_threshold를 0.1씩 증가시킵니다.
   *
   * 데모(시연) 모드 이벤트는 실제 운영 임계값을 왜곡하지 않도록 조정에서 제외한다 (FSIF-1468).
   *
   * @param camera     대상 카메라
   * @param isDemoMode 이벤트가 데모(시연) 모드에서 발생했는지 여부
   */
  private void adjustThresholdIfEnabled(Camera camera, boolean isDemoMode) {
    try {
      if (isDemoMode) {
        log.info("Skip auto threshold adjustment for demo event - Camera: {}", camera.getId());
        return;
      }
      if (camera.getIsAutoThresholdAdjustment() != null && camera.getIsAutoThresholdAdjustment()) {
        double currentThreshold = camera.getEventThreshold() != null ? camera.getEventThreshold() : 0.1;
        double newThreshold = currentThreshold + 0.1;

        // 임계값이 1.0을 초과하지 않도록 제한
        if (newThreshold > 1.0) {
          newThreshold = 1.0;
        }

        // 부동소수점 정밀도 문제 해결 (소수점 2자리로 반올림)
        newThreshold = Math.round(newThreshold * 100.0) / 100.0;

        log.info("Adjusting threshold for camera {} from {} to {}",
            camera.getId(), currentThreshold, newThreshold);

        cameraService.updateCameraThreshold(camera.getId(), newThreshold);
      }
    } catch (Exception e) {
      log.error("Failed to adjust threshold for camera {}: {}", camera.getId(), e.getMessage());
      // 임계값 조정 실패는 이벤트 생성을 방해하지 않도록 예외를 다시 던지지 않음
    }
  }
}