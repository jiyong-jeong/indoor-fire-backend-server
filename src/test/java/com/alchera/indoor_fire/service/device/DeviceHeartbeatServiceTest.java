package com.alchera.indoor_fire.service.device;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import com.alchera.indoor_fire.database.repository.DeviceRepository;

@ExtendWith(MockitoExtension.class)
class DeviceHeartbeatServiceTest {

  @Mock private JdbcTemplate jdbcTemplate;
  @Mock private DeviceRepository deviceRepository;
  @Mock private DeviceService deviceService;

  private DeviceHeartbeatService service;

  @BeforeEach
  void setUp() {
    service = new DeviceHeartbeatService(jdbcTemplate, deviceRepository, deviceService);
    ReflectionTestUtils.setField(service, "timeoutSeconds", 180L);
  }

  private void stubLock(boolean acquired) {
    when(jdbcTemplate.queryForObject(eq("SELECT pg_try_advisory_lock(?)"), eq(Boolean.class), anyLong()))
        .thenReturn(acquired);
  }

  @Test
  @DisplayName("락 획득 실패 시 아무 작업도 하지 않는다")
  void lockNotAcquired_skips() {
    stubLock(false);

    service.checkHeartbeats();

    verify(deviceRepository, never()).findIdsForHeartbeatLoss(any());
    verify(deviceService, never()).deactivateForHeartbeatLoss(any());
  }

  @Test
  @DisplayName("stale device 가 없으면 비활성화를 호출하지 않고 락을 해제한다")
  void noStaleDevices_releasesLock() {
    stubLock(true);
    when(deviceRepository.findIdsForHeartbeatLoss(any(LocalDateTime.class))).thenReturn(List.of());

    service.checkHeartbeats();

    verify(deviceService, never()).deactivateForHeartbeatLoss(any());
    verify(jdbcTemplate).queryForObject(eq("SELECT pg_advisory_unlock(?)"), eq(Boolean.class), anyLong());
  }

  @Test
  @DisplayName("stale device 각각에 대해 비활성화를 호출한다")
  void staleDevices_deactivatedEach() {
    UUID d1 = UUID.randomUUID();
    UUID d2 = UUID.randomUUID();
    stubLock(true);
    when(deviceRepository.findIdsForHeartbeatLoss(any(LocalDateTime.class))).thenReturn(List.of(d1, d2));

    service.checkHeartbeats();

    verify(deviceService).deactivateForHeartbeatLoss(d1);
    verify(deviceService).deactivateForHeartbeatLoss(d2);
    verify(jdbcTemplate).queryForObject(eq("SELECT pg_advisory_unlock(?)"), eq(Boolean.class), anyLong());
  }

  @Test
  @DisplayName("한 device 비활성화 실패가 나머지를 막지 않는다")
  void oneFailure_doesNotBlockOthers() {
    UUID d1 = UUID.randomUUID();
    UUID d2 = UUID.randomUUID();
    stubLock(true);
    when(deviceRepository.findIdsForHeartbeatLoss(any(LocalDateTime.class))).thenReturn(List.of(d1, d2));
    org.mockito.Mockito.doThrow(new RuntimeException("boom"))
        .when(deviceService).deactivateForHeartbeatLoss(d1);

    service.checkHeartbeats();

    verify(deviceService, times(1)).deactivateForHeartbeatLoss(d1);
    verify(deviceService, times(1)).deactivateForHeartbeatLoss(d2);
  }
}
