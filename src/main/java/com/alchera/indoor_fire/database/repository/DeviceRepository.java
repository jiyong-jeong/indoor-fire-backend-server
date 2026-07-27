package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;

@Repository
public interface DeviceRepository extends JpaRepository<Device, UUID> {
  Device findByNameAndIsDeletedIsFalse(String deviceName);

  List<Device> findByClientAndIsDeletedIsFalse(Client client);

  Device findByClientAndName(Client client, String deviceName);

  Device findByClientAndNameAndIsDeletedIsFalse(Client client, String deviceName);

  Device findByIdAndIsDeletedIsFalse(UUID deviceId);

  Page<Device> findByClientAndIsDeletedIsFalse(Client client, Pageable pageable);

  Page<Device> findByIsDeletedIsFalse(Pageable pageable);

  // Keep some isActive methods for backward compatibility if needed
  Device findByNameAndIsActiveIsTrue(String deviceName);

  List<Device> findByClientAndIsActiveIsTrue(Client client);

  Device findByClientAndNameAndIsActiveIsTrue(Client client, String deviceName);

  Device findByIdAndIsActiveIsTrue(UUID deviceId);

  Page<Device> findByClientAndIsActiveIsTrue(Client client, Pageable pageable);

  Page<Device> findByIsActiveIsTrue(Pageable pageable);

  // 클라이언트의 가장 오래된 디바이스 조회 (생성일 기준)
  Device findTopByClientAndIsDeletedIsFalseOrderByCreatedAtAsc(Client client);

  // 클라이언트의 모든 디바이스를 생성일 순으로 조회
  List<Device> findByClientAndIsDeletedIsFalseOrderByCreatedAtAsc(Client client);

  // 디바이스 존재 여부 확인
  boolean existsByIdAndIsDeletedIsFalse(UUID deviceId);
  
  // 활성 상태이고 삭제되지 않은 모든 디바이스 조회
  List<Device> findByIsActiveTrueAndIsDeletedFalse();

  // 실시간 업로드 옵션(is_captured_image_upload)이 켜진 device 일일 감사(FSIF-1453).
  // 시연 옵션 방치를 24시간 내 발각하기 위해 삭제되지 않은 전체 device 중 ON 만 조회한다.
  List<Device> findByIsCapturedImageUploadIsTrueAndIsDeletedIsFalseOrderByCreatedAtAsc();

  // ──────────────────────────────────────────────────────────────────────
  // AI Box heartbeat (POST /devices/config) 관리용 쿼리
  //
  // connection_status 는 PostgreSQL named ENUM 타입이라 JPQL 에서 enum 상수를 그대로 비교하면
  // Hibernate 가 `'FAILED'::connectionstatus` (Java enum 클래스명 lowercase) 로 캐스트해 PG 타입명
  // (`connection_status`) 과 불일치한다. enum 조건이 들어가는 쿼리들은 native SQL 로 두고
  // `connection_status::text` 비교로 캐스트 문제를 우회한다.
  // ──────────────────────────────────────────────────────────────────────

  // config 수신 시 호출. updatedAt 은 건드리지 않는다 (운영 변경 이력과 구분).
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Device d SET d.lastConfigAt = :now WHERE d.id = :deviceId")
  int recordConfigHeartbeat(@Param("deviceId") UUID deviceId, @Param("now") LocalDateTime now);

  // 이전 상태가 CONNECTED 가 아닐 때만 CONNECTED 로 전이 (불필요한 write 회피).
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(value = "UPDATE device SET connection_status = 'CONNECTED', updated_at = :now " +
                 "WHERE id = :deviceId AND connection_status::text <> 'CONNECTED'",
         nativeQuery = true)
  int markConnectedIfNotConnected(@Param("deviceId") UUID deviceId, @Param("now") LocalDateTime now);

  // heartbeat timeout 초과한 device 를 FAILED 로 전이.
  // 이미 FAILED 인 경우는 제외해서 카메라 벌크 비활성화가 매 주기 반복되지 않게 함.
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(value = "UPDATE device SET connection_status = 'FAILED', updated_at = :now " +
                 "WHERE id = :deviceId AND connection_status::text <> 'FAILED'",
         nativeQuery = true)
  int markFailedForHeartbeatLoss(@Param("deviceId") UUID deviceId, @Param("now") LocalDateTime now);

  // 스케줄러가 후보 device 를 찾는 쿼리.
  // last_config_at NULL (한번도 보고 안 함) 은 신규/미설치 디바이스라 제외 — 부분 인덱스와 일치.
  @Query(value = "SELECT id FROM device " +
                 "WHERE is_deleted = false " +
                 "AND last_config_at IS NOT NULL " +
                 "AND last_config_at < :threshold " +
                 "AND connection_status::text <> 'FAILED'",
         nativeQuery = true)
  List<UUID> findIdsForHeartbeatLoss(@Param("threshold") LocalDateTime threshold);
}