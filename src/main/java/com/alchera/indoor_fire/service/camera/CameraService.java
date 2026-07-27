package com.alchera.indoor_fire.service.camera;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.custom.CameraWithRecentEventDto;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.database.types.VideoInfo;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.internal.camera.ResponseDeleteAdminCameraListDto;
import com.alchera.indoor_fire.service.threshold.AutoThresholdHistoryService;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

import java.util.Set;
import java.util.HashSet;

@Service
@Slf4j
public class CameraService {

  private static final Set<String> ALLOWED_CAMERA_SORT_FIELDS = Set.of("createdAt", "name");
  private static final String DEFAULT_CAMERA_SORT_FIELD = "createdAt";
  private static final Sort.Direction DEFAULT_CAMERA_SORT_DIRECTION = Sort.Direction.DESC;
  private static final Sort DEFAULT_CAMERA_SORT =
      Sort.by(DEFAULT_CAMERA_SORT_DIRECTION, DEFAULT_CAMERA_SORT_FIELD)
          .and(Sort.by(Sort.Direction.DESC, "id"));

  private final CameraRepository cameraRepository;

  private final DeviceRepository deviceRepository;

  private final ClientRepository clientRepository;

  private final CameraConfigMemoryService cameraConfigMemoryService;

  private final AutoThresholdHistoryService autoThresholdHistoryService;

  public CameraService(CameraRepository cameraRepository,
      DeviceRepository deviceRepository,
      ClientRepository clientRepository,
      CameraConfigMemoryService cameraConfigMemoryService,
      AutoThresholdHistoryService autoThresholdHistoryService) {
    this.autoThresholdHistoryService = autoThresholdHistoryService;
    this.cameraRepository = cameraRepository;
    this.deviceRepository = deviceRepository;
    this.clientRepository = clientRepository;
    this.cameraConfigMemoryService = cameraConfigMemoryService;
  }

  public Camera createCamera(
      UUID deviceId,
      Boolean status,
      String cameraName,
      String description,
      NetworkInfo networkInfo,
      PositionInfo positionInfo,
      StreamingInfo streamingInfo,
      VideoInfo videoInfo,
      CameraType type,
      Boolean isAutoThresholdAdjustment,
      Boolean isInference) throws FireScoutError {

    Device device = deviceRepository.findById(deviceId).orElse(null);

    if (device == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Camera camera = new Camera();
    camera.setDevice(device);
    camera.setStatus(status);
    camera.setName(cameraName);
    camera.setDescription(description);
    camera.setNetworkInfo(networkInfo);
    camera.setPositionInfo(positionInfo);
    camera.setStreamingInfo(streamingInfo);
    camera.setVideoInfo(videoInfo);
    camera.setType(type != null ? type : CameraType.NORMAL);
    camera.setIsAutoThresholdAdjustment(isAutoThresholdAdjustment != null ? isAutoThresholdAdjustment : true);
    camera.setIsInference(isInference != null ? isInference : true);

    // event_threshold 기본값은 소속 device 의 fire_threshold 를 기준으로 잡는다.
    // 미설정(null)인 device 는 엔티티 기본값을 그대로 유지한다.
    if (device.getFireThreshold() != null) {
      camera.setEventThreshold(device.getFireThreshold().doubleValue());
    }

    return cameraRepository.save(camera);
  }

  public List<Camera> createCameraBulk(
      List<Camera> cameras) throws FireScoutError {

    if (cameras == null || cameras.isEmpty()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // 각 카메라의 유효성 검증
    for (Camera camera : cameras) {
      // 필수 필드 검증
      if (camera.getName() == null || camera.getName().isEmpty()) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_01);
      }
      if (camera.getDevice() == null || camera.getDevice().getId() == null) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_01);
      }

      // 생성/수정 시간 설정
      camera.setCreatedAt(LocalDateTime.now());
      camera.setUpdatedAt(LocalDateTime.now());
      camera.setIsActive(true); // 기본적으로 활성화 상태로 설정
      camera.setStatus(true); // 기본적으로 활성화 상태로 설정

    }

    // 벌크 저장
    try {
      List<Camera> savedCameras = cameraRepository.saveAll(cameras);
      return savedCameras;
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_08);
    }
  }

  public Camera updateCamera(
      UUID cameraId,
      Boolean status,
      String cameraName,
      String description,
      NetworkInfo networkInfo,
      PositionInfo positionInfo,
      StreamingInfo streamingInfo,
      VideoInfo videoInfo,
      Double eventThreshold,
      UUID deviceId,
      CameraType type,
      Boolean isAutoThresholdAdjustment,
      Boolean isInference) throws FireScoutError {

    Camera camera = cameraRepository.findById(cameraId).orElse(null);

    if (camera == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // Device 변경 처리
    if (deviceId != null) {
      Device newDevice = deviceRepository.findById(deviceId).orElse(null);
      if (newDevice == null) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_07);
      }
      camera.setDevice(newDevice);
    }

    if (status != null) {
      camera.setStatus(status);
    }
    if (cameraName != null) {
      camera.setName(cameraName);
    }
    if (description != null) {
      camera.setDescription(description);
    }
    if (networkInfo != null) {
      camera.setNetworkInfo(networkInfo);
    }
    if (positionInfo != null) {
      camera.setPositionInfo(positionInfo);
    }
    if (streamingInfo != null) {
      camera.setStreamingInfo(streamingInfo);
    }
    if (videoInfo != null) {
      camera.setVideoInfo(videoInfo);
    }

    Double thresholdBefore = null;
    boolean thresholdChanged = false;
    if (eventThreshold != null) {
      thresholdBefore = camera.getEventThreshold();
      camera.setEventThreshold(eventThreshold);
      // BackOffice 가 PUT 에 현재 threshold 를 항상 실어 보내므로, 실제 값이 바뀔 때만 MANUAL 이력을 남긴다.
      thresholdChanged = !java.util.Objects.equals(thresholdBefore, eventThreshold);
    }

    if (type != null) {
      camera.setType(type);
    }

    if (isAutoThresholdAdjustment != null) {
      camera.setIsAutoThresholdAdjustment(isAutoThresholdAdjustment);
    }

    if (isInference != null) {
      camera.setIsInference(isInference);
      // 토글을 off 로 바꾸면 동기화 제외로 lastProcessedAt 갱신이 멈춰, 메모리 캐시에 동결된 항목이
      // stale 로 오판돼 어떤 스케줄러 경로(개별/배치)로든 status=false 로 강등될 수 있다.
      // 캐시에서 즉시 제거해 동결 항목 자체가 생기지 않게 한다. (FSIF-1469)
      if (!isInference) {
        cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
      }
    }

    Camera saved = cameraRepository.save(camera);

    // 관리자 수동 threshold 변경 이력 기록 — FSIF-1478
    if (thresholdChanged) {
      autoThresholdHistoryService.record(
          saved, thresholdBefore, saved.getEventThreshold(), ThresholdChangeSource.MANUAL);
    }

    return saved;
  }

  public Camera getCameraDetail(UUID cameraId) throws FireScoutError {
    Camera camera = cameraRepository.findByIdAndIsDeletedFalse(cameraId);
    if (camera == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return camera;
  }

  /**
   * 카메라의 이벤트 임계값만 업데이트합니다.
   * 
   * @param cameraId       카메라 ID
   * @param eventThreshold 새로운 임계값 (0.0 - 1.0)
   * @return 업데이트된 카메라 엔티티
   * @throws FireScoutError 카메라를 찾을 수 없거나 업데이트 실패 시
   */
  public Camera updateCameraThreshold(UUID cameraId, Double eventThreshold) throws FireScoutError {
    Camera camera = cameraRepository.findById(cameraId).orElse(null);

    if (camera == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    if (eventThreshold != null) {
      // 임계값 범위 검증 (0.0 - 1.0)
      if (eventThreshold < 0.0 || eventThreshold > 1.0) {
        log.warn("Invalid threshold value {} for camera {}. Clamping to valid range.",
            eventThreshold, cameraId);
        eventThreshold = Math.max(0.0, Math.min(1.0, eventThreshold));
      }

      Double before = camera.getEventThreshold();
      camera.setEventThreshold(eventThreshold);
      camera.setUpdatedAt(LocalDateTime.now());
      Camera saved = cameraRepository.save(camera);

      // 자동 조정 이력 기록 (값이 실제로 바뀌지 않은 clamp 케이스도 남긴다) — FSIF-1478
      autoThresholdHistoryService.record(saved, before, eventThreshold, ThresholdChangeSource.AUTO);
      return saved;
    }

    return cameraRepository.save(camera);
  }

  public Page<Camera> getCameraByDevice(UUID deviceId, int page, int size) throws FireScoutError {
    return getCameraByDevice(deviceId, page, size, DEFAULT_CAMERA_SORT);
  }

  public Page<Camera> getCameraByDevice(UUID deviceId, int page, int size, Sort sort) throws FireScoutError {
    Device device = deviceRepository.findById(deviceId).orElse(null);

    if (device == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Sort.Order nameOrder = sort.getOrderFor("name");
    if (nameOrder != null) {
      return cameraRepository.findByDeviceNaturalNameSort(
          deviceId, nameOrder.getDirection().name(), PageRequest.of(page, size));
    }

    Page<CameraWithRecentEventDto> cameraWithRecentEventDto = cameraRepository.findByDeviceWithRecentEvent(device,
        PageRequest.of(page, size, sort));

    List<Camera> cameras = cameraWithRecentEventDto.getContent().stream().map(CameraWithRecentEventDto::getCamera)
        .collect(Collectors.toList());

    Page<Camera> cameraPage = new PageImpl<>(
        cameras, cameraWithRecentEventDto.getPageable(), cameraWithRecentEventDto.getTotalElements());

    return cameraPage;
  }

  public Page<Camera> getCameraByClient(UUID clientId, int page, int size) throws FireScoutError {
    return getCameraByClient(clientId, page, size, DEFAULT_CAMERA_SORT);
  }

  public Page<Camera> getCameraByClient(UUID clientId, int page, int size, Sort sort) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Sort.Order nameOrder = sort.getOrderFor("name");
    if (nameOrder != null) {
      return cameraRepository.findByClientNaturalNameSort(
          clientId, nameOrder.getDirection().name(), PageRequest.of(page, size));
    }

    Page<CameraWithRecentEventDto> cameraWithRecentEventDto = cameraRepository.findByClientWithRecentEvent(client,
        PageRequest.of(page, size, sort));

    List<Camera> cameras = cameraWithRecentEventDto.getContent().stream().map(CameraWithRecentEventDto::getCamera)
        .collect(Collectors.toList());

    Page<Camera> cameraPage = new PageImpl<>(
        cameras, cameraWithRecentEventDto.getPageable(), cameraWithRecentEventDto.getTotalElements());

    return cameraPage;
  }

  public List<Camera> getCameraAllByClient(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    List<Camera> cameras = cameraRepository.findByClient(client);

    return cameras;
  }

  public Camera deleteCamera(UUID cameraId) throws FireScoutError {
    Camera camera = cameraRepository.findById(cameraId).orElse(null);

    if (camera == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    LocalDateTime now = LocalDateTime.now();
    camera.setIsDeleted(true);
    camera.setStatus(false);
    camera.setIsActive(false);
    camera.setDeletedAt(now);
    camera.setUpdatedAt(now);
    camera.setName(camera.getName() + "_deleted_" + now.toString());
    
    // 메모리에서 카메라 처리 시간 정보 제거
    cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
    log.info("Removed camera {} from memory cache due to deletion", cameraId);
    
    cameraRepository.save(camera);
    return camera;
  }

  @Transactional
  public ResponseDeleteAdminCameraListDto deleteCameras(
      List<UUID> cameraIds) throws FireScoutError {

    List<UUID> deletedCameraIds = new ArrayList<>();
    List<UUID> failedCameraIds = new ArrayList<>();

    if (cameraIds == null || cameraIds.isEmpty()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    for (UUID cameraId : cameraIds) {
      try {
        Camera camera = cameraRepository.findById(cameraId).orElse(null);
        if (camera == null) {
          failedCameraIds.add(cameraId);
          continue;
        }
        Camera deletedCamera = deleteCamera(cameraId);
        if (deletedCamera != null) {
          deletedCameraIds.add(deletedCamera.getId());
        } else {
          failedCameraIds.add(cameraId);
        }
      } catch (Exception e) {
        log.error("Error deleting camera with ID {}: {}", cameraId, e.getMessage());
        deletedCameraIds.add(cameraId);
      }
    }
    return new ResponseDeleteAdminCameraListDto(deletedCameraIds, failedCameraIds);
  }

  public Page<Camera> searchCamerasByClient(
      UUID clientId,
      String name,
      String building,
      String floor,
      String detail,
      int page,
      int size) throws FireScoutError {
    return searchCamerasByClient(clientId, name, building, floor, detail, page, size,
        DEFAULT_CAMERA_SORT_FIELD, DEFAULT_CAMERA_SORT_DIRECTION.name());
  }

  public Page<Camera> searchCamerasByClient(
      UUID clientId,
      String name,
      String building,
      String floor,
      String detail,
      int page,
      int size,
      String sortField,
      String sortDirection) throws FireScoutError {

    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    // JSON 키 이름들
    String buildingKey = "building";
    String floorKey = "floor";
    String detailKey = "detail";

    log.warn("Searching cameras for clientId: {}, name: {}, building: {}, floor: {}, detail: {}, sortBy: {} {}",
        clientId, name, building, floor, detail, sortField, sortDirection);
    try {
      Page<Camera> cameras = cameraRepository.searchCamerasByClient(
          clientId,
          name,
          building,
          buildingKey,
          floor,
          floorKey,
          detail,
          detailKey,
          sortField,
          sortDirection,
          PageRequest.of(page, size));

      // 검색 결과가 없어도 빈 페이지를 정상 반환
      log.info("Search completed for clientId {}: found {} cameras", clientId, cameras.getTotalElements());
      return cameras;
    } catch (Exception e) {
      log.error("Error searching cameras for clientId {}: {}", clientId, e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
  }

  // 통합된 카메라 조회/검색 메소드
  public Page<Camera> getCamerasWithOptionalSearch(
      UUID deviceId,
      UUID clientId,
      String name,
      String building,
      String floor,
      String detail,
      int page,
      int size,
      String sortBy,
      String sortDirection) throws FireScoutError {

    String sortField = resolveSortField(sortBy);
    Sort.Direction direction = resolveSortDirection(sortDirection);
    Sort sort = Sort.by(direction, sortField).and(Sort.by(Sort.Direction.DESC, "id"));

    // 검색 조건이 있는지 확인
    boolean hasSearchCriteria = (name != null && !name.trim().isEmpty()) ||
        (building != null && !building.trim().isEmpty()) ||
        (floor != null && !floor.trim().isEmpty()) ||
        (detail != null && !detail.trim().isEmpty());

    if (hasSearchCriteria) {
      // 검색 모드
      if (clientId == null) {
        throw new FireScoutError(BaseResponseEnumCode.CODE_01);
      }
      return searchCamerasByClient(clientId, name, building, floor, detail, page, size,
          sortField, direction.name());
    } else {
      // 기존 조회 모드
      if (deviceId == null) {
        if (clientId == null) {
          throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }
        return getCameraByClient(clientId, page, size, sort);
      } else {
        if (clientId == null) {
          throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }
        return getCameraByDevice(deviceId, page, size, sort);
      }
    }
  }

  private String resolveSortField(String sortBy) throws FireScoutError {
    if (sortBy == null || sortBy.isBlank()) {
      return DEFAULT_CAMERA_SORT_FIELD;
    }
    String trimmed = sortBy.trim();
    // 프론트엔드 호환: cameraName 별칭을 엔티티 필드 name 으로 매핑
    if ("cameraName".equals(trimmed)) {
      trimmed = "name";
    }
    if (!ALLOWED_CAMERA_SORT_FIELDS.contains(trimmed)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
    return trimmed;
  }

  private Sort.Direction resolveSortDirection(String sortDirection) throws FireScoutError {
    if (sortDirection == null || sortDirection.isBlank()) {
      return DEFAULT_CAMERA_SORT_DIRECTION;
    }
    try {
      return Sort.Direction.fromString(sortDirection.trim());
    } catch (IllegalArgumentException e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
  }

  public List<Camera> getCamerasByDemoMode(Boolean isDemoMode) {
    return cameraRepository.findByIsDemoMode(isDemoMode);
  }

  public List<Camera> getCamerasByDeviceAndDemoMode(UUID deviceId, Boolean isDemoMode) {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      return new ArrayList<>();
    }
    return cameraRepository.findByDeviceAndIsDemoMode(device, isDemoMode);
  }

  public Camera save(Camera camera) {
    return cameraRepository.save(camera);
  }

  public List<Camera> getCamerasByClientAndDemoMode(UUID clientId, Boolean isDemoMode) {
    Client client = clientRepository.findById(clientId).orElse(null);
    if (client == null) {
      return new ArrayList<>();
    }
    return cameraRepository.findByClientAndIsDemoMode(client, isDemoMode);
  }

  public List<Camera> getCamerasByType(CameraType type) {
    return cameraRepository.findByType(type);
  }

  public List<Camera> getCamerasByDeviceAndType(UUID deviceId, CameraType type) {
    Device device = deviceRepository.findById(deviceId).orElse(null);
    if (device == null) {
      return new ArrayList<>();
    }
    return cameraRepository.findByDeviceAndType(device, type);
  }

  @Transactional
  public int updateCameraLastProcessedAtIfNewer(UUID cameraId, LocalDateTime newProcessedAt) {
    LocalDateTime now = LocalDateTime.now();
    return cameraRepository.updateLastProcessedAtIfNewer(cameraId, newProcessedAt, now);
  }

  @Transactional
  public int deactivateInactiveCameras(int inactiveMinutes) {
    LocalDateTime thresholdTime = LocalDateTime.now().minusMinutes(inactiveMinutes);
    LocalDateTime now = LocalDateTime.now();

    // 먼저 비활성화할 카메라 수 조회
    long countToDeactivate = cameraRepository.countInactiveCameras(thresholdTime);
    log.info("Found {} cameras to deactivate (inactive for more than {} minutes)",
        countToDeactivate, inactiveMinutes);

    if (countToDeactivate > 0) {
      // 배치 업데이트로 한 번에 처리
      int deactivatedCount = cameraRepository.deactivateInactiveCameras(thresholdTime, now);
      log.info("Successfully deactivated {} cameras", deactivatedCount);
      return deactivatedCount;
    }

    return 0;
  }

  @Transactional
  public void deactivateSingleCamera(UUID cameraId) {
    try {
      Camera camera = cameraRepository.findById(cameraId).orElse(null);
      if (camera != null && camera.getStatus()) {
        // 감지 토글 off 카메라는 동기화 제외로 lastProcessedAt 갱신이 의도적으로 멈춘다.
        // 이를 stale(장애)로 오판해 비활성화하면 안 되므로 건너뛴다.
        // (메모리 캐시에 남아있는 off 카메라의 개별/배치 경로까지 함께 방어) (FSIF-1469)
        if (camera.getIsInference() != null && !camera.getIsInference()) {
          cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
          log.debug("Camera {} skipped from stale deactivation (detection toggle off)", cameraId);
          return;
        }
        camera.setStatus(false);
        camera.setUpdatedAt(LocalDateTime.now());
        cameraRepository.save(camera);

        // 비활성화된 카메라는 메모리에서도 제거
        cameraConfigMemoryService.removeCameraProcessedTime(cameraId);
        
        log.debug("Camera {} status set to false due to old processed time and removed from memory", cameraId);
      }
    } catch (Exception e) {
      log.error("Failed to deactivate camera {}: {}", cameraId, e.getMessage());
    }
  }

  @Transactional
  public void updateCameraStatusByMonitoring(Device device, List<UUID> disconnectedCameraIds) {
    log.info("Updating camera status for device: {}, disconnected cameras: {}",
        device.getId(), disconnectedCameraIds != null ? disconnectedCameraIds.size() : 0);

    // 디바이스에 연결된 모든 카메라 조회
    List<Camera> deviceCameras = cameraRepository.findByDevice(device);

    if (deviceCameras == null || deviceCameras.isEmpty()) {
      log.warn("No cameras found for device: {}", device.getId());
      return;
    }

    // 연결 끊긴 카메라 ID Set으로 변환 (빠른 검색을 위해)
    Set<UUID> disconnectedCameraSet = disconnectedCameraIds != null ? new HashSet<>(disconnectedCameraIds)
        : new HashSet<>();

    LocalDateTime now = LocalDateTime.now();
    int updatedCount = 0;

    // 각 카메라의 상태 업데이트
    for (Camera camera : deviceCameras) {
      // cameras 배열에 있으면 연결 끊김(false), 없으면 연결됨(true)
      Boolean newStatus = !disconnectedCameraSet.contains(camera.getId());

      // 상태가 변경된 경우에만 업데이트
      if (!newStatus.equals(camera.getStatus())) {
        camera.setStatus(newStatus);
        camera.setUpdatedAt(now);

        // 연결된 카메라는 lastProcessedAt도 업데이트
        if (newStatus) {
          camera.setLastProcessedAt(now);
        }

        cameraRepository.save(camera);
        updatedCount++;

        log.debug("Camera {} status updated to: {}", camera.getId(), newStatus);
      }
    }

    log.info("Camera status update completed. Total cameras: {}, Updated: {}, Connected: {}, Disconnected: {}",
        deviceCameras.size(),
        updatedCount,
        deviceCameras.size() - disconnectedCameraSet.size(),
        disconnectedCameraSet.size());
  }

  /**
   * 활성 상태인 카메라 중 lastProcessedAt이 지정된 시간보다 오래된 카메라 ID 목록 조회
   * @param thresholdTime 임계 시간 (이 시간보다 오래된 카메라를 찾음)
   * @return 오래된 카메라 ID 목록
   */
  public List<UUID> findActiveCamerasWithStaleProcessedTime(LocalDateTime thresholdTime) {
    return cameraRepository.findActiveCamerasWithStaleProcessedTime(thresholdTime);
  }
}
