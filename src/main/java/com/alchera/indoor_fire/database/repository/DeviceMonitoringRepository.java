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

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceMonitoring;

@Repository
public interface DeviceMonitoringRepository extends JpaRepository<DeviceMonitoring, UUID> {
  
  // 디바이스별 모니터링 데이터 조회
  List<DeviceMonitoring> findByDevice(Device device);
  
  // 디바이스별 모니터링 데이터 페이징 조회
  Page<DeviceMonitoring> findByDeviceOrderByCreatedAtDesc(Device device, Pageable pageable);
  
  // 특정 날짜의 디바이스 모니터링 데이터 조회
  @Query("SELECT dm FROM DeviceMonitoring dm WHERE dm.device = :device " +
         "AND DATE(dm.createdAt) = DATE(:date) ORDER BY dm.createdAt DESC")
  List<DeviceMonitoring> findByDeviceAndDate(@Param("device") Device device, 
                                              @Param("date") LocalDateTime date);
  
  // 기간별 디바이스 모니터링 데이터 조회
  @Query("SELECT dm FROM DeviceMonitoring dm WHERE dm.device.id = :deviceId " +
         "AND dm.createdAt BETWEEN :startDate AND :endDate ORDER BY dm.createdAt DESC")
  List<DeviceMonitoring> findByDeviceIdAndDateRange(@Param("deviceId") UUID deviceId,
                                                     @Param("startDate") LocalDateTime startDate,
                                                     @Param("endDate") LocalDateTime endDate);
  
  // 가장 최근 모니터링 데이터 조회
  Optional<DeviceMonitoring> findTopByDeviceOrderByCreatedAtDesc(Device device);
  
  // 특정 기간의 모니터링 데이터 조회 (Device 정보 포함)
  @Query("SELECT dm FROM DeviceMonitoring dm LEFT JOIN FETCH dm.device WHERE dm.createdAt BETWEEN :startDate AND :endDate")
  List<DeviceMonitoring> findByCreatedAtBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
  
  // 디바이스별 평균 통계 조회
  @Query("SELECT AVG(dm.avgFrameCaptureSuccessRate) as avgSuccessRate, " +
         "AVG(dm.avgProcessingTimeMs) as avgProcessingTime, " +
         "AVG(dm.avgFireDetectionTimeMs) as avgFireDetectionTime, " +
         "AVG(dm.avgAnonymizationTimeMs) as avgAnonymizationTime, " +
         "SUM(dm.cameraDisconnectedCount) as totalDisconnected " +
         "FROM DeviceMonitoring dm " +
         "WHERE dm.device.id = :deviceId " +
         "AND dm.createdAt BETWEEN :startDate AND :endDate")
  Object[] getAverageStatistics(@Param("deviceId") UUID deviceId,
                                @Param("startDate") LocalDateTime startDate,
                                @Param("endDate") LocalDateTime endDate);
  
  // 클라이언트의 모든 디바이스 모니터링 데이터 조회
  @Query("SELECT dm FROM DeviceMonitoring dm " +
         "JOIN dm.device d " +
         "WHERE d.client.id = :clientId " +
         "AND dm.createdAt BETWEEN :startDate AND :endDate " +
         "ORDER BY dm.createdAt DESC")
  Page<DeviceMonitoring> findByClientIdAndDateRange(@Param("clientId") UUID clientId,
                                                     @Param("startDate") LocalDateTime startDate,
                                                     @Param("endDate") LocalDateTime endDate,
                                                     Pageable pageable);
  
  // 특정 기간 동안 임계값을 초과한 모니터링 데이터 조회
  @Query("SELECT dm FROM DeviceMonitoring dm WHERE dm.device.id = :deviceId " +
         "AND dm.createdAt BETWEEN :startDate AND :endDate " +
         "AND (dm.avgProcessingTimeMs > :processingTimeThreshold " +
         "OR dm.avgFrameCaptureSuccessRate < :successRateThreshold " +
         "OR dm.cameraDisconnectedCount > :disconnectedThreshold) " +
         "ORDER BY dm.createdAt DESC")
  List<DeviceMonitoring> findAnomalyData(@Param("deviceId") UUID deviceId,
                                         @Param("startDate") LocalDateTime startDate,
                                         @Param("endDate") LocalDateTime endDate,
                                         @Param("processingTimeThreshold") Double processingTimeThreshold,
                                         @Param("successRateThreshold") Double successRateThreshold,
                                         @Param("disconnectedThreshold") Integer disconnectedThreshold);
  
  // 오래된 모니터링 데이터 삭제용
  @Query("DELETE FROM DeviceMonitoring dm WHERE dm.createdAt < :cutoffDate")
  void deleteOldMonitoringData(@Param("cutoffDate") LocalDateTime cutoffDate);
}