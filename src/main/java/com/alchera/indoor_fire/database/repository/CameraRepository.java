package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.custom.CameraWithRecentEventDto;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.CameraType;

@Repository
public interface CameraRepository extends JpaRepository<Camera, UUID> {
    List<Camera> findByDeviceAndIsDeletedFalse(
            Device device);

    @Query("SELECT c FROM Camera c WHERE c.id = :id AND c.isDeleted = false")
    Camera findByIdAndIsDeletedFalse(@Param("id") UUID id);

    @Query("SELECT c FROM Camera c WHERE c.device = :device AND c.isDeleted = false")
    List<Camera> findByDevice(@Param("device") Device device);

    @Query("SELECT c FROM Camera c WHERE c.device = :device AND c.isDeleted = false")
    Page<Camera> findByDevice(@Param("device") Device device, Pageable pageable);

    @Query("SELECT c FROM Camera c LEFT JOIN FETCH c.recentEvent WHERE c.device = :device ORDER BY c.createdAt DESC")
    Page<Camera> findByDeviceOrderByCreatedAtAscWithRecentEvent(
            @Param("device") Device device,
            Pageable pageable);

    // 정렬은 Pageable.sort에 위임. 호출부에서 반드시 Sort를 지정할 것.
    @Query("SELECT NEW com.alchera.indoor_fire.database.custom.CameraWithRecentEventDto(c.id, c.isDemoMode, c.device, c.status, c.name, c.description, c.createdAt, c.updatedAt, c.positionInfo, c.networkInfo, c.streamingInfo, c.videoInfo, c.recentImagePath, c.type, e) "
            + "FROM Camera c LEFT JOIN c.recentEvent e " + "WHERE c.device = :device " + "AND c.isDeleted = false "
            + "AND c.isActive = true")
    Page<CameraWithRecentEventDto> findByDeviceWithRecentEvent(@Param("device") Device device,
            Pageable pageable);

    // 정렬은 Pageable.sort에 위임. 호출부에서 반드시 Sort를 지정할 것.
    @Query("SELECT NEW com.alchera.indoor_fire.database.custom.CameraWithRecentEventDto(c.id, c.isDemoMode, c.device, c.status, c.name, c.description, c.createdAt, c.updatedAt, c.positionInfo, c.networkInfo, c.streamingInfo, c.videoInfo, c.recentImagePath, c.type, e) "
            + "FROM Camera c LEFT JOIN c.recentEvent e " + "JOIN c.device d " + "JOIN d.client cl "
            + "WHERE cl = :client "
            + "AND c.isDeleted = false")
    Page<CameraWithRecentEventDto> findByClientWithRecentEvent(@Param("client") Client client, Pageable pageable);

    // 카메라 이름 자연 정렬 (Cam 1, Cam 2, Cam 10, Cam 11 ...). PG regex/substring 기반.
    @Query(value = "SELECT c.* FROM camera c "
            + "JOIN device d ON c.device_id = d.id "
            + "JOIN client cl ON d.client_id = cl.id "
            + "WHERE cl.id = :clientId AND c.is_deleted = false "
            + "ORDER BY "
            + "CASE WHEN :sortDirection = 'ASC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END ASC, "
            + "CASE WHEN :sortDirection = 'DESC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END DESC, "
            + "c.id DESC",
            countQuery = "SELECT COUNT(c.id) FROM camera c "
                    + "JOIN device d ON c.device_id = d.id "
                    + "JOIN client cl ON d.client_id = cl.id "
                    + "WHERE cl.id = :clientId AND c.is_deleted = false",
            nativeQuery = true)
    Page<Camera> findByClientNaturalNameSort(
            @Param("clientId") UUID clientId,
            @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = "SELECT c.* FROM camera c "
            + "WHERE c.device_id = :deviceId AND c.is_deleted = false AND c.is_active = true "
            + "ORDER BY "
            + "CASE WHEN :sortDirection = 'ASC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END ASC, "
            + "CASE WHEN :sortDirection = 'DESC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END DESC, "
            + "c.id DESC",
            countQuery = "SELECT COUNT(c.id) FROM camera c "
                    + "WHERE c.device_id = :deviceId AND c.is_deleted = false AND c.is_active = true",
            nativeQuery = true)
    Page<Camera> findByDeviceNaturalNameSort(
            @Param("deviceId") UUID deviceId,
            @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query("SELECT c FROM Camera c JOIN c.device d WHERE d.client = :client AND d.isActive = true AND c.status = true AND c.isActive = true AND c.isDeleted = false")
    List<Camera> findByClient(@Param("client") Client client);

    // sortField/sortDirection은 서비스 레이어에서 화이트리스트 검증된 값만 전달됨.
    // Spring Data는 native query에 Pageable.sort를 자동 주입하지 않아 CASE ORDER BY로 처리.
    @Query(value = "SELECT c.id, c.device_id, c.status, c.name, c.description, "
            + "c.created_at, c.updated_at, c.position, c.network, c.streaming, "
            + "c.video, c.recent_image_path, c.recent_event_id, c.is_active, "
            + "c.deleted_at, c.is_deleted, c.last_processed_at, c.is_demo_mode, c.event_threshold " + "FROM camera c "
            + "JOIN device d ON c.device_id = d.id AND d.is_deleted = false " + "JOIN client cl ON d.client_id = cl.id "
            + "WHERE cl.id = :clientId " + "AND c.is_active = true " + "AND c.is_deleted = false "
            + "AND (:name IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :name, '%'))) "
            + "AND (:building IS NULL OR LOWER(c.position->>:buildingKey) LIKE LOWER(CONCAT('%', :building, '%'))) "
            + "AND (:floor IS NULL OR LOWER(c.position->>:floorKey) LIKE LOWER(CONCAT('%', :floor, '%'))) "
            + "AND (:detail IS NULL OR LOWER(c.position->>:detailKey) LIKE LOWER(CONCAT('%', :detail, '%'))) "
            + "ORDER BY "
            + "CASE WHEN :sortField = 'name' AND :sortDirection = 'ASC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END ASC, "
            + "CASE WHEN :sortField = 'name' AND :sortDirection = 'DESC' THEN ("
            + "  SELECT string_agg("
            + "    CASE WHEN m[1] ~ '^\\d+$' THEN lpad(m[1], 12, '0') ELSE LOWER(m[1]) END,"
            + "    '' ORDER BY ord"
            + "  ) FROM regexp_matches(c.name, '\\d+|\\D+', 'g') WITH ORDINALITY AS u(m, ord)"
            + ") END DESC, "
            + "CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'ASC' THEN c.created_at END ASC, "
            + "CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'DESC' THEN c.created_at END DESC, "
            + "c.id DESC", countQuery = "SELECT COUNT(c.id) FROM camera c "
                    + "JOIN device d ON c.device_id = d.id AND d.is_deleted = false "
                    + "JOIN client cl ON d.client_id = cl.id "
                    + "WHERE cl.id = :clientId " + "AND c.is_active = true " + "AND c.is_deleted = false "
                    + "AND (:name IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :name, '%'))) "
                    + "AND (:building IS NULL OR LOWER(c.position->>:buildingKey) LIKE LOWER(CONCAT('%', :building, '%'))) "
                    + "AND (:floor IS NULL OR LOWER(c.position->>:floorKey) LIKE LOWER(CONCAT('%', :floor, '%'))) "
                    + "AND (:detail IS NULL OR LOWER(c.position->>:detailKey) LIKE LOWER(CONCAT('%', :detail, '%')))", nativeQuery = true)
    Page<Camera> searchCamerasByClient(
            @Param("clientId") UUID clientId,
            @Param("name") String name,
            @Param("building") String building,
            @Param("buildingKey") String buildingKey,
            @Param("floor") String floor,
            @Param("floorKey") String floorKey,
            @Param("detail") String detail,
            @Param("detailKey") String detailKey,
            @Param("sortField") String sortField,
            @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Modifying
    // 2025-02-19: 조건 제거 - 카메라가 보고를 했다면 무조건 status = true로 설정
    // 이유: /devices/config API 호출 자체가 카메라가 살아있다는 증거
    // - 시간 비교 조건이 status 업데이트를 막는 문제 해결
    // - lastProcessedAt이 이미 최신이어도 status는 true로 변경되어야 함
    // 2026-03-06: isDeleted=false 조건 추가 - 삭제된 카메라는 업데이트하지 않음
    @Query("UPDATE Camera c SET c.lastProcessedAt = :newProcessedAt, c.updatedAt = :updatedAt, c.status = true " +
            "WHERE c.id = :cameraId AND c.isDeleted = false")
    int updateLastProcessedAtIfNewer(@Param("cameraId") UUID cameraId,
            @Param("newProcessedAt") java.time.LocalDateTime newProcessedAt,
            @Param("updatedAt") java.time.LocalDateTime updatedAt);

    // 감지 토글 off 카메라는 stale 자동 비활성화에서 제외한다(위 findActiveCamerasWithStaleProcessedTime 와 동일 취지).
    // 현재 호출처는 주석 처리된 죽은 코드지만, 재활성화 시 off 카메라가 status=false 로 강등되는 지뢰를 남기지 않도록 함께 가드한다. (FSIF-1469)
    @Modifying
    @Query("UPDATE Camera c SET c.status = false, c.updatedAt = :now " +
            "WHERE c.status = true " +
            "AND c.lastProcessedAt IS NOT NULL " +
            "AND c.lastProcessedAt < :thresholdTime " +
            "AND c.isActive = true " +
            "AND c.isDeleted = false " +
            "AND c.isInference = true")
    int deactivateInactiveCameras(@Param("thresholdTime") java.time.LocalDateTime thresholdTime,
            @Param("now") java.time.LocalDateTime now);

    @Query("SELECT COUNT(c) FROM Camera c " + "WHERE c.status = true " + "AND c.lastProcessedAt IS NOT NULL "
            + "AND c.lastProcessedAt < :thresholdTime " + "AND c.isActive = true " + "AND c.isDeleted = false")
    long countInactiveCameras(@Param("thresholdTime") java.time.LocalDateTime thresholdTime);

    List<Camera> findByType(CameraType type);

    List<Camera> findByDeviceAndType(Device device, CameraType type);

    @Query("SELECT c FROM Camera c JOIN c.device d JOIN d.client cl WHERE cl = :client AND c.isDeleted = false AND d.isDeleted = false ORDER BY c.name ASC")
    List<Camera> findAllByClientForReport(@Param("client") Client client);

    @Query("SELECT c FROM Camera c JOIN c.device d WHERE c.isDemoMode = :isDemoMode AND c.isDeleted = false AND d.isDeleted = false AND c.isActive = true AND d.isActive = true")
    List<Camera> findByIsDemoMode(@Param("isDemoMode") Boolean isDemoMode);

    @Query("SELECT c FROM Camera c JOIN c.device d WHERE d = :device AND c.isDemoMode = :isDemoMode AND c.isDeleted = false AND d.isDeleted = false AND c.isActive = true")
    List<Camera> findByDeviceAndIsDemoMode(@Param("device") Device device, @Param("isDemoMode") Boolean isDemoMode);

    @Query("SELECT c FROM Camera c JOIN c.device d JOIN d.client cl WHERE cl = :client AND c.isDemoMode = :isDemoMode AND c.isDeleted = false AND d.isDeleted = false AND c.isActive = true AND d.isActive = true")
    List<Camera> findByClientAndIsDemoMode(@Param("client") Client client, @Param("isDemoMode") Boolean isDemoMode);

    // 감지 토글 off 카메라는 동기화 목록에서 의도적으로 제외되어 lastProcessedAt 갱신이 멈춘다.
    // 이를 stale(장애)로 오판해 자동 비활성화하면 의도적으로 끈 카메라와 실제 장애 카메라가 구분되지 않으므로,
    // stale 판정에서 isInference=false 카메라를 제외한다. (FSIF-1469)
    @Query("SELECT c.id FROM Camera c " +
           "WHERE c.status = true " +
           "AND c.isActive = true " +
           "AND c.isDeleted = false " +
           "AND c.isInference = true " +
           "AND (c.lastProcessedAt IS NULL OR c.lastProcessedAt < :thresholdTime)")
    List<UUID> findActiveCamerasWithStaleProcessedTime(@Param("thresholdTime") java.time.LocalDateTime thresholdTime);

    // AI Box heartbeat 끊김 시 해당 device 의 모든 활성 카메라를 일괄 비활성화.
    // Camera 의 JSON 필드들(@JdbcTypeCode JSON) 이 dirty 상태로 자동 재flush 되어 벌크 UPDATE 가
    // 덮어써지는 사고를 막기 위해 clear/flush 를 명시. 호출자는 영속 Camera 를 들고있지 말 것.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Camera c SET c.status = false, c.updatedAt = :now " +
           "WHERE c.device.id = :deviceId " +
           "AND c.status = true " +
           "AND c.isDeleted = false")
    int deactivateCamerasByDevice(@Param("deviceId") UUID deviceId,
                                  @Param("now") java.time.LocalDateTime now);

    // 메모리 캐시(CameraConfigMemoryService)에서 제거할 카메라 ID 목록을 얻기 위한 조회.
    // device 비활성화 시 stale 데이터로 재활성화되지 않도록 메모리도 비울 때 사용.
    @Query("SELECT c.id FROM Camera c WHERE c.device.id = :deviceId AND c.isDeleted = false")
    List<UUID> findIdsByDeviceId(@Param("deviceId") UUID deviceId);
}
