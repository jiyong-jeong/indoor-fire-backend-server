package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.DeviceUpdateHistory;
import com.alchera.indoor_fire.database.types.ServiceTarget;

@Repository
public interface DeviceUpdateHistoryRepository extends JpaRepository<DeviceUpdateHistory, UUID> {
  List<DeviceUpdateHistory> findByDevice(Device device);
  
  List<DeviceUpdateHistory> findByDeviceOrderByCreatedAtDesc(Device device);
  
  List<DeviceUpdateHistory> findByDeviceAndServiceTarget(Device device, ServiceTarget serviceTarget);
  
  List<DeviceUpdateHistory> findByDeviceAndServiceTargetOrderByCreatedAtDesc(Device device, ServiceTarget serviceTarget);
  
  List<DeviceUpdateHistory> findByDeviceAndCreatedAtBetween(Device device, LocalDateTime startDate, LocalDateTime endDate);
  
  List<DeviceUpdateHistory> findByDeviceAndResult(Device device, Boolean result);
  
  DeviceUpdateHistory findTopByDeviceAndServiceTargetOrderByCreatedAtDesc(Device device, ServiceTarget serviceTarget);
}