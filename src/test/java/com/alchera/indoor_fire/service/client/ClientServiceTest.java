package com.alchera.indoor_fire.service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.dto.error.FireScoutError;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

  @Mock private ClientRepository clientRepository;
  @Mock private DeviceRepository deviceRepository;
  @Mock private CameraRepository cameraRepository;
  @Mock private UserRepository userRepository;

  @InjectMocks private ClientService clientService;

  private Client activeClient(String name) {
    Client c = new Client();
    c.setName(name);
    c.setIsActive(true);
    c.setIsDeleted(false);
    return c;
  }

  @Test
  @DisplayName("createClient — 중복 이름(활성)이면 CODE_01")
  void createClient_duplicate_throws() {
    when(clientRepository.findByNameAndIsActiveIsTrue("dup")).thenReturn(activeClient("dup"));

    assertThatThrownBy(() -> clientService.createClient(
        "dup", "d", "addr", true, false, false, true, "12345", CustomerType.GENERAL))
        .isInstanceOf(FireScoutError.class);
  }

  @Test
  @DisplayName("createClient — 신규 이름이면 저장 후 반환")
  void createClient_new_saves() throws FireScoutError {
    when(clientRepository.findByNameAndIsActiveIsTrue("new")).thenReturn(null);
    when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

    Client created = clientService.createClient(
        "new", "desc", "addr", true, null, null, null, "12345", null);

    assertThat(created.getName()).isEqualTo("new");
    assertThat(created.getCustomerType()).isEqualTo(CustomerType.GENERAL);
    assertThat(created.getIsCommissioningMode()).isFalse();
    assertThat(created.getIsFireAlertEnabled()).isTrue();
  }

  @Test
  @DisplayName("createClient — SPECIAL_CARE 요청이 와도 GENERAL 로 고정 (FSIF-1466)")
  void createClient_specialCare_coercedToGeneral() throws FireScoutError {
    when(clientRepository.findByNameAndIsActiveIsTrue("sc")).thenReturn(null);
    when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

    Client created = clientService.createClient(
        "sc", "desc", "addr", true, null, null, null, "12345", CustomerType.SPECIAL_CARE);

    assertThat(created.getCustomerType()).isEqualTo(CustomerType.GENERAL);
  }

  @Test
  @DisplayName("updateClient — SPECIAL_CARE 요청이 와도 GENERAL 로 고정 (FSIF-1466)")
  void updateClient_specialCare_coercedToGeneral() throws FireScoutError {
    Client existing = activeClient("upd");
    existing.setCustomerType(CustomerType.SPECIAL_CARE);
    UUID id = UUID.randomUUID();
    when(clientRepository.findById(id)).thenReturn(Optional.of(existing));
    when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

    Client updated = clientService.updateClient(
        id, null, null, null, null, null, null, null, null, CustomerType.SPECIAL_CARE);

    assertThat(updated.getCustomerType()).isEqualTo(CustomerType.GENERAL);
  }

  @Test
  @DisplayName("checkClient — 존재하지 않으면 CODE_07")
  void checkClient_notFound_throws() {
    when(clientRepository.findByNameAndIsActiveIsTrue("ghost")).thenReturn(null);

    assertThatThrownBy(() -> clientService.checkClient("ghost"))
        .isInstanceOf(FireScoutError.class);
  }

  @Test
  @DisplayName("checkClient — 활성 클라이언트면 true")
  void checkClient_active_true() throws FireScoutError {
    when(clientRepository.findByNameAndIsActiveIsTrue("ok")).thenReturn(activeClient("ok"));

    assertThat(clientService.checkClient("ok")).isTrue();
  }

  @Test
  @DisplayName("getClient — 없거나 삭제됨이면 CODE_07")
  void getClient_deleted_throws() {
    Client deleted = activeClient("d");
    deleted.setIsDeleted(true);
    UUID id = UUID.randomUUID();
    when(clientRepository.findById(id)).thenReturn(Optional.of(deleted));

    assertThatThrownBy(() -> clientService.getClient(id)).isInstanceOf(FireScoutError.class);
  }

  @Test
  @DisplayName("getClient — 정상 조회")
  void getClient_ok() throws FireScoutError {
    Client c = activeClient("ok");
    UUID id = UUID.randomUUID();
    when(clientRepository.findById(id)).thenReturn(Optional.of(c));

    assertThat(clientService.getClient(id)).isSameAs(c);
  }

  @Test
  @DisplayName("isAdminClient — name=admin 이면 true, 그 외 false")
  void isAdminClient() throws FireScoutError {
    UUID adminId = UUID.randomUUID();
    UUID normalId = UUID.randomUUID();
    when(clientRepository.findById(adminId)).thenReturn(Optional.of(activeClient("admin")));
    when(clientRepository.findById(normalId)).thenReturn(Optional.of(activeClient("A123456")));

    assertThat(clientService.isAdminClient(adminId)).isTrue();
    assertThat(clientService.isAdminClient(normalId)).isFalse();
  }

  @Test
  @DisplayName("getClientCount — 삭제되지 않은 클라이언트 수를 int 로 반환")
  void getClientCount() throws FireScoutError {
    when(clientRepository.countByIsDeletedFalse()).thenReturn(7L);

    assertThat(clientService.getClientCount()).isEqualTo(7);
  }
}
