package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.custom.CustomEventDto;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Event;

@Repository
public interface EventRepository extends JpaRepository<Event, UUID> {
  Event[] findByDevice(Device device);

  Event[] findByCamera(Camera camera);

  Page<Event> findByDevice(Device device, Pageable pageable);

  @Query("SELECT new com.alchera.indoor_fire.database.custom.CustomEventDto(e, " +
      "CASE WHEN uech.id IS NOT NULL THEN true ELSE false END) " +
      "FROM Event e " +
      "LEFT JOIN UserEventCheckHistories uech ON e.id = uech.event.id AND uech.user.id = :userId " +
      "WHERE e.device = :device AND e.isVisible = true AND e.isCommissioningMode = false")
  Page<CustomEventDto> findEventsByDeviceWithCheckStatus(@Param("device") Device device,
      @Param("userId") UUID userId, Pageable pageable);

  @Query("SELECT new com.alchera.indoor_fire.database.custom.CustomEventDto(e, " +
      "CASE WHEN uech.id IS NOT NULL THEN true ELSE false END) " +
      "FROM Event e " +
      "JOIN e.device d " +
      "JOIN d.client c " +
      "LEFT JOIN UserEventCheckHistories uech ON e.id = uech.event.id AND uech.user.id = :userId " +
      "WHERE c = :client AND e.isVisible = true AND e.isCommissioningMode = false")
  Page<CustomEventDto> findEventsByClientWithCheckStatus(@Param("client") Client client,
      @Param("userId") UUID userId, Pageable pageable);

  Event findTopByCameraOrderByEventTimeDesc(Camera camera);

  // isVisible=true인 이벤트만 조회하는 메서드들
  @Query("SELECT e FROM Event e WHERE e.device = :device AND e.isVisible = true")
  Event[] findVisibleEventsByDevice(@Param("device") Device device);

  @Query("SELECT e FROM Event e WHERE e.camera = :camera AND e.isVisible = true")
  Event[] findVisibleEventsByCamera(@Param("camera") Camera camera);

  @Query("SELECT e FROM Event e WHERE e.device = :device AND e.isVisible = true")
  Page<Event> findVisibleEventsByDevice(@Param("device") Device device, Pageable pageable);

  @Query("SELECT e FROM Event e WHERE e.camera = :camera AND e.isVisible = true ORDER BY e.eventTime DESC")
  Event findTopVisibleByCameraOrderByEventTimeDesc(@Param("camera") Camera camera);

  // 주간 리포트용 쿼리 — 시운전(is_commissioning_mode)·시연(is_demo_mode) 이벤트는 집계에서 제외 (FSIF-1482)
  @Query("SELECT COUNT(e) FROM Event e WHERE e.camera.id = :cameraId AND e.eventTime BETWEEN :start AND :end AND e.isVisible = true AND e.isCommissioningMode = false AND e.isDemoMode = false")
  int countAlarmsByCamera(@Param("cameraId") UUID cameraId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

  // 주간 리포트 탐지 수 / '고객 직접 조치' — 기간 내 client 단위 event row 수 (시운전·시연 제외, 가시 이벤트만)
  // 삭제된 카메라/장비의 이벤트는 제외해 카메라별 목록(findAllByClientForReport)과 집계 기준을 맞춘다. (FSIF-1467)
  @Query("SELECT COUNT(e) FROM Event e WHERE e.camera.device.client.id = :clientId AND e.camera.isDeleted = false AND e.camera.device.isDeleted = false AND e.eventTime BETWEEN :start AND :end AND e.isVisible = true AND e.isCommissioningMode = false AND e.isDemoMode = false")
  long countByClientIdAndEventTimeBetween(@Param("clientId") UUID clientId,
      @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

  @Query("SELECT e FROM Event e WHERE e.camera.id = :cameraId AND e.eventTime BETWEEN :start AND :end AND e.isVisible = true AND e.isCommissioningMode = false AND e.isDemoMode = false ORDER BY e.eventTime ASC")
  List<Event> findFirstAlarmByCamera(@Param("cameraId") UUID cameraId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);

  @Query("SELECT e FROM Event e WHERE e.camera.id = :cameraId AND e.eventTime BETWEEN :start AND :end AND e.isVisible = true AND e.isCommissioningMode = false AND e.isDemoMode = false AND e.imagePath IS NOT NULL ORDER BY e.eventTime DESC")
  List<Event> findRepresentativeImageEvent(@Param("cameraId") UUID cameraId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end, Pageable pageable);
}
