package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.database.entity.DisconnectedCamera;

@Repository
public interface DisconnectedCameraRepository extends JpaRepository<DisconnectedCamera, UUID> {
  
  // 특정 모니터링 데이터에 대한 연결 끊긴 카메라 목록 조회
  List<DisconnectedCamera> findByDeviceMonitoring(DeviceMonitoring deviceMonitoring);
  
  // 특정 디바이스의 연결 끊긴 카메라 목록 조회
  List<DisconnectedCamera> findByDevice(Device device);
  
  // 특정 카메라의 연결 끊김 이력 조회
  List<DisconnectedCamera> findByCameraOrderByCreatedAtDesc(Camera camera);
  
  // 특정 기간 동안의 연결 끊긴 카메라 조회
  List<DisconnectedCamera> findByCreatedAtBetween(LocalDateTime startDate, LocalDateTime endDate);
  
  // 특정 디바이스의 특정 기간 동안 연결 끊긴 카메라 조회
  @Query("SELECT dc FROM DisconnectedCamera dc WHERE dc.device = :device AND dc.createdAt BETWEEN :startDate AND :endDate")
  List<DisconnectedCamera> findByDeviceAndDateRange(
      @Param("device") Device device,
      @Param("startDate") LocalDateTime startDate,
      @Param("endDate") LocalDateTime endDate);
  
  // 특정 카메라가 최근에 연결이 끊겼는지 확인
  @Query("SELECT COUNT(dc) > 0 FROM DisconnectedCamera dc WHERE dc.camera = :camera AND dc.createdAt > :since")
  boolean existsByCameraAndCreatedAtAfter(
      @Param("camera") Camera camera,
      @Param("since") LocalDateTime since);
  
  // 특정 모니터링 ID에 대한 연결 끊긴 카메라 목록 조회
  @Query("SELECT dc FROM DisconnectedCamera dc " +
         "JOIN FETCH dc.camera c " +
         "JOIN FETCH dc.device d " +
         "JOIN FETCH d.client cl " +
         "WHERE dc.deviceMonitoring.id = :monitoringId")
  List<DisconnectedCamera> findByMonitoringIdWithDetails(@Param("monitoringId") UUID monitoringId);
}