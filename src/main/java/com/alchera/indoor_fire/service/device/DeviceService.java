package com.alchera.indoor_fire.service.device;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.config.DemoModeConfig;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.DeviceUpdateHistory;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.database.types.ConnectionStatus;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseDeleteAdminDeviceListDto;
import com.alchera.indoor_fire.service.camera.CameraConfigMemoryService;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DeviceService {
  private final DeviceRepository deviceRepository;
  private final ClientRepository clientRepository;
  private final CameraRepository cameraRepository;
  private final DeviceUpdateHistoryService deviceUpdateHistoryService;
  private final DemoModeConfig demoModeConfig;
  private final CameraConfigMemoryService cameraConfigMemoryService;

  public DeviceService(
      DeviceRepository deviceRepository,
      ClientRepository clientRepository,
      CameraRepository cameraRepository,
      DeviceUpdateHistoryService deviceUpdateHistoryService,
      DemoModeConfig demoModeConfig,
      CameraConfigMemoryService cameraConfigMemoryService) {
    this.clientRepository = clientRepository;
    this.deviceRepository = deviceRepository;
    this.cameraRepository = cameraRepository;
    this.deviceUpdateHistoryService = deviceUpdateHistoryService;
    this.demoModeConfig = demoModeConfig;
    this.cameraConfigMemoryService = cameraConfigMemoryService;
  }

  public Device createDevice(
      UUID clientId,
      String name,
      String description,
      Float fireThreshold,
      Float smokeThreshold,
      Float personThreshold,
      Float plateThreshold,
      Boolean isActive,
      Boolean isCapturedImageUpload,
      Integer imageCaptureInterval,
      Boolean isVlmBypass,
      Boolean isInferenceBypass,
      Boolean isAnonymizationBypass,
      String accessIp,
      String accessName,
      String accessPassword) throws FireScoutError {

    LocalDateTime now = LocalDateTime.now();
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || !client.getIsActive()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    Device isDeviceAlreadyExist = deviceRepository.findByClientAndNameAndIsDeletedIsFalse(client, name);

    if (isDeviceAlreadyExist != null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Device device = new Device();
    device.setName(name);
    device.setDescription(description);
    device.setCreatedAt(now);
    device.setUpdatedAt(now);
    device.setIsActive(isActive != null ? isActive : true);
    device.setIsDeleted(false);
    device.setClient(client);
    device.setIsVlmBypass(isVlmBypass != null ? isVlmBypass : false);
    device.setIsCapturedImageUpload(isCapturedImageUpload != null ? isCapturedImageUpload : false);
    device.setImageCaptureInterval(imageCaptureInterval != null ? imageCaptureInterval : 10);
    device.setIsInferenceBypass(isInferenceBypass != null ? isInferenceBypass : false);
    device.setIsAnonymizationBypass(isAnonymizationBypass != null ? isAnonymizationBypass : false);
    device.setFireThreshold(fireThreshold != null ? fireThreshold : 0.1f);
    device.setSmokeThreshold(smokeThreshold != null ? smokeThreshold : 0.1f);
    device.setPersonThreshold(personThreshold != null ? personThreshold : 0.1f);
    device.setPlateThreshold(plateThreshold != null ? plateThreshold : 0.1f);

    device.setAccessIp(accessIp);

    if (accessName != null) {
      device.setAccessName(accessName);
    }
    if (accessPassword != null) {
      device.setAccessPassword(accessPassword);
    }

    return deviceRepository.save(device);
  }

  public Device updateDevice(
      UUID deviceId,
      String name,
      String description,
      Boolean isActive,
      Boolean isVlmBypass,
      Boolean isCapturedImageUpload,
      Boolean isInferenceBypass,
      Boolean isAnonymizationBypass,
      Float fireThreshold,
      Float smokeThreshold,
      Float personThreshold,
      Float plateThreshold,
      Integer imageCaptureInterval,
      String accessIp,
      String accessName,
      String accessPassword,
      String deviceWorkingDirectoryPath,
      String aiBoxVersion,
      String aiBoxUpdatedAt,
      String aiBoxCreatedAt,
      String detectionApiServiceVersion,
      String detectionApiServiceUpdatedAt,
      String detectionApiServiceCreatedAt,
      String createdAt,
      ConnectionStatus connectionStatus) throws FireScoutError {

    Device device = deviceRepository.findById(deviceId).orElse(null);

    if (device == null || device.getIsDeleted()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    if (name != null) {
      device.setName(name);
    }

    if (description != null) {
      device.setDescription(description);
    }

    if (isActive != null) {
      device.setIsActive(isActive);
    }

    if (isVlmBypass != null) {
      device.setIsVlmBypass(isVlmBypass);
    }

    if (isCapturedImageUpload != null) {
      device.setIsCapturedImageUpload(isCapturedImageUpload);
    }

    if (isInferenceBypass != null) {
      device.setIsInferenceBypass(isInferenceBypass);
    }

    if (isAnonymizationBypass != null) {
      device.setIsAnonymizationBypass(isAnonymizationBypass);
    }

    if (fireThreshold != null) {
      device.setFireThreshold(fireThreshold);
    }

    if (smokeThreshold != null) {
      device.setSmokeThreshold(smokeThreshold);
    }

    if (personThreshold != null) {
      device.setPersonThreshold(personThreshold);
    }

    if (plateThreshold != null) {
      device.setPlateThreshold(plateThreshold);
    }

    if (imageCaptureInterval != null) {
      device.setImageCaptureInterval(imageCaptureInterval);
    }

    if (accessIp != null) {
      device.setAccessIp(accessIp);
    }

    if (accessName != null) {
      device.setAccessName(accessName);
    }

    if (accessPassword != null) {
      device.setAccessPassword(accessPassword);
    }

    if (deviceWorkingDirectoryPath != null) {
      device.setDeviceWorkingDirectoryPath(deviceWorkingDirectoryPath);
    }

    // Track AI Box version update
    if (aiBoxVersion != null && !aiBoxVersion.equals(device.getAiBoxVersion())) {
      String previousVersion = device.getAiBoxVersion();
      device.setAiBoxVersion(aiBoxVersion);

      // Create update history record
      try {
        LocalDateTime aiBoxCreatedTime = aiBoxCreatedAt != null ? LocalDateTime.parse(aiBoxCreatedAt) : null;
        LocalDateTime completedAt = aiBoxUpdatedAt != null ? LocalDateTime.parse(aiBoxUpdatedAt) : LocalDateTime.now();

        createVersionUpdateHistory(
            deviceId,
            ServiceTarget.AI_BOX,
            previousVersion,
            aiBoxVersion,
            "AI Box version updated via API",
            aiBoxCreatedTime,
            completedAt);
      } catch (Exception e) {
        log.error("Failed to create AI Box update history: {}", e.getMessage());
      }
    }

    if (aiBoxUpdatedAt != null) {
      device.setAiBoxUpdatedAt(LocalDateTime.parse(aiBoxUpdatedAt));
    }

    // Track Detection API Service version update
    if (detectionApiServiceVersion != null
        && !detectionApiServiceVersion.equals(device.getDetectionApiServiceVersion())) {
      String previousVersion = device.getDetectionApiServiceVersion();
      device.setDetectionApiServiceVersion(detectionApiServiceVersion);

      // Create update history record
      try {
        LocalDateTime detectionCreatedTime = detectionApiServiceCreatedAt != null
            ? LocalDateTime.parse(detectionApiServiceCreatedAt)
            : null;
        LocalDateTime completedAt = detectionApiServiceUpdatedAt != null
            ? LocalDateTime.parse(detectionApiServiceUpdatedAt)
            : LocalDateTime.now();

        createVersionUpdateHistory(
            deviceId,
            ServiceTarget.DETECTION_API_SERVICE,
            previousVersion,
            detectionApiServiceVersion,
            "Detection API Service version updated via API",
            detectionCreatedTime,
            completedAt);
      } catch (Exception e) {
        log.error("Failed to create Detection API Service update history: {}", e.getMessage());
      }
    }

    if (detectionApiServiceUpdatedAt != null) {
      device.setDetectionApiServiceUpdatedAt(LocalDateTime.parse(detectionApiServiceUpdatedAt));
    }

    if (connectionStatus != null) {
      device.setConnectionStatus(connectionStatus);
    }

    if (createdAt != null) {
      device.setCreatedAt(LocalDateTime.parse(createdAt));
    }

    device.setUpdatedAt(LocalDateTime.now());

    return deviceRepository.save(device);
  }

  public List<Device> getDeviceList(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || !client.getIsActive()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return deviceRepository.findByClientAndIsDeletedIsFalse(client);
  }

  public Page<Device> getDeviceListWithPagination(UUID clientId, int page, int size) throws FireScoutError {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

    if (clientId != null) {
      Client client = clientRepository.findById(clientId).orElse(null);
      if (client == null || !client.getIsActive()) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      return deviceRepository.findByClientAndIsDeletedIsFalse(client, pageable);
    } else {
      return deviceRepository.findByIsDeletedIsFalse(pageable);
    }
  }

  public Device getDeviceById(UUID deviceId) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null || device.getIsDeleted()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return device;
  }

  public Device getDeviceDetail(UUID deviceId) throws FireScoutError {
    Device device = deviceRepository.findByIdAndIsDeletedIsFalse(deviceId);
    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return device;
  }

  public Device deleteDevice(
      UUID deviceId) throws FireScoutError {

    Device device = deviceRepository.findByIdAndIsDeletedIsFalse(deviceId);
    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    LocalDateTime now = LocalDateTime.now();
    String timestamp = now.toString().replace(":", "-").replace(".", "-");

    // Soft delete all cameras belonging to this device
    List<Camera> cameras = cameraRepository.findByDevice(device);
    if (cameras != null) {
      for (Camera camera : cameras) {
        // Rename camera to avoid name conflicts
        String originalCameraName = camera.getName();
        camera.setName(originalCameraName + "_deleted_" + timestamp);
        camera.setIsDeleted(true);
        camera.setStatus(false);
        camera.setIsActive(false);
        camera.setDeletedAt(now);
        camera.setUpdatedAt(now);
        cameraRepository.save(camera);
      }
    }

    // Soft delete the device and rename to avoid name conflicts
    String originalDeviceName = device.getName();
    device.setName(originalDeviceName + "_deleted_" + timestamp);
    device.setIsDeleted(true);
    device.setIsActive(false);
    device.setDeletedAt(now);
    device.setUpdatedAt(now);
    return deviceRepository.save(device);
  }

  public Device getDefaultDevice(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || !client.getIsActive()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // 클라이언트의 가장 오래된 디바이스를 가져옴 (생성일 기준 오름차순)
    Device device = deviceRepository.findTopByClientAndIsDeletedIsFalseOrderByCreatedAtAsc(client);

    if (device == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    return device;
  }

  public List<Device> getDevicesByClientOrderByCreatedAt(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || !client.getIsActive()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // 클라이언트의 디바이스 목록을 생성일 기준 오름차순으로 조회
    List<Device> devices = deviceRepository.findByClientAndIsDeletedIsFalseOrderByCreatedAtAsc(client);
    return devices;
  }

  public ResponseDeleteAdminDeviceListDto deleteDevices(
      List<UUID> deviceIds) throws FireScoutError {

    List<UUID> deletedDeviceIds = new ArrayList<>();
    List<UUID> failedDeviceIds = new ArrayList<>();

    if (deviceIds == null || deviceIds.isEmpty()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    for (UUID deviceId : deviceIds) {
      try {
        Device device = deviceRepository.findById(deviceId).orElse(null);
        if (device == null) {
          failedDeviceIds.add(deviceId);
          continue;
        }
        Device deletedDevice = deleteDevice(deviceId);
        if (deletedDevice != null) {
          deletedDeviceIds.add(deletedDevice.getId());
        } else {
          failedDeviceIds.add(deviceId);
        }
      } catch (Exception e) {
        log.error("Error deleting device with ID {}: {}", deviceId, e.getMessage());
        failedDeviceIds.add(deviceId);
      }
    }
    return new ResponseDeleteAdminDeviceListDto(deletedDeviceIds, failedDeviceIds);
  }

  public boolean existsById(UUID deviceId) {
    return deviceRepository.existsByIdAndIsDeletedIsFalse(deviceId);
  }

  @Transactional
  public void activateDemoMode(UUID clientId) throws FireScoutError {
    List<Device> devices = getDevicesByClientOrderByCreatedAt(clientId);
    for (Device device : devices) {
      device.setPreDemoIsVlmBypass(device.getIsVlmBypass());
      device.setPreDemoIsInferenceBypass(device.getIsInferenceBypass());
      device.setPreDemoIsAnonymizationBypass(device.getIsAnonymizationBypass());
      device.setPreDemoIsCapturedImageUpload(device.getIsCapturedImageUpload());
      device.setPreDemoImageCaptureInterval(device.getImageCaptureInterval());

      device.setIsVlmBypass(demoModeConfig.isVlmBypass());
      device.setIsInferenceBypass(demoModeConfig.isInferenceBypass());
      device.setIsAnonymizationBypass(demoModeConfig.isAnonymizationBypass());
      device.setIsCapturedImageUpload(demoModeConfig.isCapturedImageUpload());
      device.setImageCaptureInterval(demoModeConfig.getImageCaptureInterval());
      device.setUpdatedAt(LocalDateTime.now());
      deviceRepository.save(device);
      log.info("Applied demo mode config to device {}", device.getId());
    }
  }

  @Transactional
  public void deactivateDemoMode(UUID clientId) throws FireScoutError {
    List<Device> devices = getDevicesByClientOrderByCreatedAt(clientId);
    for (Device device : devices) {
      if (device.getPreDemoIsVlmBypass() == null) {
        log.warn("No pre-demo snapshot found for device {} - skipping restore", device.getId());
        continue;
      }
      device.setIsVlmBypass(device.getPreDemoIsVlmBypass());
      device.setIsInferenceBypass(device.getPreDemoIsInferenceBypass());
      device.setIsAnonymizationBypass(device.getPreDemoIsAnonymizationBypass());
      device.setIsCapturedImageUpload(device.getPreDemoIsCapturedImageUpload());
      device.setImageCaptureInterval(device.getPreDemoImageCaptureInterval());

      device.setPreDemoIsVlmBypass(null);
      device.setPreDemoIsInferenceBypass(null);
      device.setPreDemoIsAnonymizationBypass(null);
      device.setPreDemoIsCapturedImageUpload(null);
      device.setPreDemoImageCaptureInterval(null);
      device.setUpdatedAt(LocalDateTime.now());
      deviceRepository.save(device);
      log.info("Restored device {} config from pre-demo snapshot", device.getId());
    }
  }

  /**
   * Helper method to create version update history
   */
  private void createVersionUpdateHistory(
      UUID deviceId,
      ServiceTarget serviceTarget,
      String previousVersion,
      String newVersion,
      String description,
      LocalDateTime createdAt,
      LocalDateTime completedAt) throws FireScoutError {

    // Start the update with custom createdAt
    DeviceUpdateHistory history = deviceUpdateHistoryService.startUpdateWithCustomTime(
        deviceId,
        serviceTarget,
        previousVersion != null ? previousVersion : "unknown",
        newVersion,
        description,
        createdAt,
        completedAt);

    log.info("Created update history for device: {}, service: {}, version: {} -> {}, createdAt: {}, completedAt: {}",
        deviceId, serviceTarget, previousVersion, newVersion, createdAt, completedAt);
  }

  /**
   * 모니터링 데이터로부터 디바이스 버전 정보 및 연결 상태 업데이트
   * 
   * @param deviceId            디바이스 ID
   * @param aiBoxVersion        AI Box 버전
   * @param detectionApiVersion Detection API 버전
   */
  @Transactional
  public void updateDeviceVersionsAndStatus(UUID deviceId, String aiBoxVersion, String detectionApiVersion)
      throws FireScoutError {
    Device device = getDeviceById(deviceId);
    LocalDateTime now = LocalDateTime.now();
    boolean updated = false;

    // 연결 상태를 CONNECTED로 업데이트
    if (device.getConnectionStatus() != ConnectionStatus.CONNECTED) {
      device.setConnectionStatus(ConnectionStatus.CONNECTED);
      updated = true;
      log.info("Updated device {} connection status to CONNECTED", deviceId);
    }

    // AI Box 버전 업데이트
    if (aiBoxVersion != null && !aiBoxVersion.equals(device.getAiBoxVersion())) {
      String previousVersion = device.getAiBoxVersion();
      device.setAiBoxVersion(aiBoxVersion);
      device.setAiBoxUpdatedAt(now);
      updated = true;
      log.info("Updated AI Box version for device {}: {} -> {}",
          deviceId, previousVersion, aiBoxVersion);
    }

    // Detection API 버전 업데이트
    if (detectionApiVersion != null && !detectionApiVersion.equals(device.getDetectionApiServiceVersion())) {
      String previousVersion = device.getDetectionApiServiceVersion();
      device.setDetectionApiServiceVersion(detectionApiVersion);
      device.setDetectionApiServiceUpdatedAt(now);
      updated = true;
      log.info("Updated Detection API version for device {}: {} -> {}",
          deviceId, previousVersion, detectionApiVersion);
    }

    if (updated) {
      device.setUpdatedAt(now);
      deviceRepository.save(device);
    }
  }

  // ──────────────────────────────────────────────────────────────────────
  // AI Box heartbeat (POST /devices/config)
  // ──────────────────────────────────────────────────────────────────────

  /**
   * POST /devices/config 수신 시각을 DB 에 기록한다.
   *
   * 멀티 인스턴스 + non-sticky LB 환경 대응을 위해 인메모리가 아닌 DB 컬럼을 진실의 원천으로 사용.
   * 매 config 마다 단일 row UPDATE 만 발생하므로 부하는 무시할 만함.
   */
  @Transactional
  public void recordConfigHeartbeat(UUID deviceId) {
    LocalDateTime now = LocalDateTime.now();
    deviceRepository.recordConfigHeartbeat(deviceId, now);
  }

  /**
   * connectionStatus 가 CONNECTED 가 아니면 CONNECTED 로 전이한다.
   *
   * AI Box 가 다시 살아나서 config 를 보내기 시작했을 때 호출. FAILED → CONNECTED 복구 경로.
   * 카메라 status 복구는 카메라가 자기 processed_time 을 다시 보고하면
   * {@code CameraRepository#updateLastProcessedAtIfNewer} 가 알아서 처리한다 ("보고했다면 살아있다").
   */
  @Transactional
  public void markConnected(UUID deviceId) {
    int updated = deviceRepository.markConnectedIfNotConnected(deviceId, LocalDateTime.now());
    if (updated > 0) {
      log.info("Device {} connection status recovered to CONNECTED", deviceId);
    }
  }

  /**
   * heartbeat timeout 초과 device 를 FAILED 로 전이하고 소속 카메라를 일괄 비활성화한다.
   *
   * 처리 순서:
   * 1) {@code device.connection_status = FAILED}
   * 2) 소속 카메라 메모리 캐시 비우기 (10분 카메라 스케줄러가 stale 데이터로 status=true 로 되돌리는 것 차단)
   * 3) {@code camera.status = false} 벌크 UPDATE
   *
   * 카메라 row 를 영속 컨텍스트에 올리지 않고 벌크 UPDATE 만 수행하므로
   * Camera 의 JSON 필드 dirty-flush 로 인한 덮어쓰기를 회피한다.
   */
  @Transactional
  public void deactivateForHeartbeatLoss(UUID deviceId) {
    LocalDateTime now = LocalDateTime.now();

    int deviceUpdated = deviceRepository.markFailedForHeartbeatLoss(deviceId, now);
    if (deviceUpdated == 0) {
      // 다른 인스턴스가 먼저 처리했거나 device 가 이미 FAILED. no-op.
      log.debug("Device {} already in FAILED state, skipping", deviceId);
      return;
    }

    List<UUID> cameraIds = cameraRepository.findIdsByDeviceId(deviceId);
    for (UUID cameraId : cameraIds) {
      cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
    }

    int cameraUpdated = cameraRepository.deactivateCamerasByDevice(deviceId, now);
    log.warn("Device {} marked FAILED due to heartbeat loss. Deactivated {} cameras.",
        deviceId, cameraUpdated);
  }
}
