package com.alchera.indoor_fire.util.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.error.FireScoutError;

@ExtendWith(MockitoExtension.class)
class EventValidationUtilTest {

  @Mock private Camera camera;
  @Mock private Device device;
  @Mock private Client client;

  @Test
  @DisplayName("status=true 카메라는 검증을 통과한다")
  void validateCamera_active_ok() {
    when(camera.getStatus()).thenReturn(true);
    assertThatCode(() -> EventValidationUtil.validateCamera(camera)).doesNotThrowAnyException();
  }

  @Test
  @DisplayName("status=false 카메라는 FireScoutError")
  void validateCamera_inactive_throws() {
    when(camera.getStatus()).thenReturn(false);
    assertThatThrownBy(() -> EventValidationUtil.validateCamera(camera))
        .isInstanceOf(FireScoutError.class);
  }

  @Test
  @DisplayName("null 카메라는 FireScoutError")
  void validateCamera_null_throws() {
    assertThatThrownBy(() -> EventValidationUtil.validateCamera(null))
        .isInstanceOf(FireScoutError.class);
  }

  @Test
  @DisplayName("clientId 가 일치하면 접근 허용")
  void validateClientAccess_match_ok() {
    UUID clientId = UUID.randomUUID();
    when(camera.getDevice()).thenReturn(device);
    when(device.getClient()).thenReturn(client);
    when(client.getId()).thenReturn(clientId);

    assertThatCode(() -> EventValidationUtil.validateClientAccess(camera, clientId))
        .doesNotThrowAnyException();
  }

  @Test
  @DisplayName("clientId 가 다르면 FireScoutError")
  void validateClientAccess_mismatch_throws() {
    when(camera.getDevice()).thenReturn(device);
    when(device.getClient()).thenReturn(client);
    when(client.getId()).thenReturn(UUID.randomUUID());

    assertThatThrownBy(() -> EventValidationUtil.validateClientAccess(camera, UUID.randomUUID()))
        .isInstanceOf(FireScoutError.class);
  }
}
