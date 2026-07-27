package com.alchera.indoor_fire.service.client;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.internal.client.ResponseDeleteAdminClientListDto;
import com.alchera.indoor_fire.dto.response.internal.client.ResultGetAdminClientDto;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@Service
@Slf4j
public class ClientService {
  private final ClientRepository clientRepository;
  private final DeviceRepository deviceRepository;
  private final CameraRepository cameraRepository;
  private final UserRepository userRepository;

  public ClientService(
      ClientRepository clientRepository,
      DeviceRepository deviceRepository,
      CameraRepository cameraRepository,
      UserRepository userRepository) {
    this.clientRepository = clientRepository;
    this.deviceRepository = deviceRepository;
    this.cameraRepository = cameraRepository;
    this.userRepository = userRepository;
  }

  public Client createClient(
      String name,
      String description,
      String address,
      Boolean eventImage,
      Boolean isCommissioningMode,
      Boolean isDemoMode,
      Boolean isFireAlertEnabled,
      String zipCode,
      CustomerType customerType) throws FireScoutError {

    Client isClientAlreadyExist = clientRepository.findByNameAndIsActiveIsTrue(name);

    if (isClientAlreadyExist != null && isClientAlreadyExist.getIsActive())
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);

    LocalDateTime now = LocalDateTime.now();
    Client client = new Client();
    client.setName(name);
    client.setDescription(description);
    client.setCreatedAt(now);
    client.setUpdatedAt(now);
    client.setAddress(address);
    client.setEventImage(eventImage);
    client.setIsCommissioningMode(isCommissioningMode != null ? isCommissioningMode : false);
    client.setIsDemoMode(isDemoMode != null ? isDemoMode : false);
    client.setIsFireAlertEnabled(isFireAlertEnabled != null ? isFireAlertEnabled : true);
    client.setZipCode(zipCode);
    // FSIF-1466: SPECIAL_CARE 셋업을 비활성화한다. 요청에 SPECIAL_CARE 가 와도 무시하고 항상 GENERAL 로 고정.
    client.setCustomerType(CustomerType.GENERAL);

    try {
      return clientRepository.save(client);
    } catch (Exception e) {
      log.error("Error saving client to database", e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
  }

  public Boolean checkClient(String name) throws FireScoutError {
    Client client = clientRepository.findByNameAndIsActiveIsTrue(name);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    Boolean isActive = client.getIsActive();

    if (!isActive)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return true;
  }

  public Client getClient(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || client.getIsDeleted())
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return client;
  }

  public ResultGetAdminClientDto getClientWithCounts(UUID clientId) throws FireScoutError {
    Object[] result = (Object[]) clientRepository.findClientWithCount(clientId);

    log.info("result: {}", result);

    if (result == null || result.length < 3 || result[0] == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    Client client = (Client) result[0];
    if (client.getIsDeleted()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }

    Number userCount = (Number) result[1];
    Number cameraCount = (Number) result[2];

    ResultGetAdminClientDto dto = new ResultGetAdminClientDto();
    dto.setUuid(client.getId());
    dto.setName(client.getName());
    dto.setDescription(client.getDescription());
    dto.setAddress(client.getAddress());
    dto.setUserCount(userCount.intValue());
    dto.setCameraCount(cameraCount.intValue());
    dto.setCreatedAt(client.getCreatedAt());
    dto.setUpdatedAt(client.getUpdatedAt());
    dto.setIsActive(client.getIsActive());
    dto.setEventImage(client.getEventImage());
    dto.setIsCommissioningMode(client.getIsCommissioningMode());
    dto.setIsDemoMode(client.getIsDemoMode());
    dto.setIsFireAlertEnabled(client.getIsFireAlertEnabled());
    dto.setZipCode(client.getZipCode());
    dto.setAiboxInstalledAt(client.getAiboxInstalledAt());
    dto.setOpenBetaStartedAt(client.getOpenBetaStartedAt());
    dto.setReleasedAt(client.getReleasedAt());
    dto.setMonitoringStartedAt(client.getMonitoringStartedAt());
    dto.setIsDeleted(client.getIsDeleted());
    dto.setDeletedAt(client.getDeletedAt());
    dto.setCustomerType(client.getCustomerType());
    return dto;
  }

  public Client getClientByName(String name) throws FireScoutError {
    Client client = clientRepository.findByNameAndIsActiveIsTrueAndIsDeletedFalse(name);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return client;
  }

  public Client getClientById(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null || client.getIsDeleted())
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return client;
  }

  public Client deleteClient(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findByIdAndIsActiveIsTrueAndIsDeletedFalse(clientId);

    if (client == null || client.getIsDeleted())
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    List<Device> devices = deviceRepository.findByClientAndIsActiveIsTrue(client);

    LocalDateTime now = LocalDateTime.now();

    String timestamp = now.toString().replace(":", "-").replace(".", "-");

    // Soft delete devices and cameras
    if (devices != null) {
      for (Device device : devices) {
        // Rename device to avoid name conflicts
        String originalDeviceName = device.getName();
        device.setName(originalDeviceName + "_deleted_" + timestamp);
        device.setIsDeleted(true);
        device.setIsActive(false);
        device.setDeletedAt(now);
        device.setUpdatedAt(now);
        deviceRepository.save(device);

        List<Camera> cameras = cameraRepository.findByDevice(device);
        if (cameras != null) {
          for (Camera camera : cameras) {
            // Rename camera to avoid name conflicts
            String originalCameraName = camera.getName();
            camera.setName(originalCameraName + "_deleted_" + timestamp);
            camera.setIsDeleted(true);
            camera.setStatus(false);
            camera.setIsActive(false);
            camera.setDeletedAt(now);
            camera.setUpdatedAt(now);
            cameraRepository.save(camera);
          }
        }
      }
    }

    // Soft delete users
    List<User> users = userRepository.findByClientAndIsActiveTrue(client);
    if (users != null) {
      for (User user : users) {
        // Rename user to avoid name conflicts
        String originalUserName = user.getName();
        user.setName(originalUserName + "_deleted_" + timestamp);
        user.setIsDeleted(true);
        user.setActive(false);
        user.setDeletedAt(now);
        user.setUpdatedAt(now);
        userRepository.save(user);
      }
    }

    // Soft delete client and rename to avoid name/address conflicts
    String originalClientName = client.getName();
    client.setName(originalClientName + "_deleted_" + timestamp);
    String originalClientAddress = client.getAddress();
    client.setAddress(originalClientAddress + "_deleted_" + timestamp);
    client.setIsDeleted(true);
    client.setIsActive(false);
    client.setDeletedAt(now);
    client.setUpdatedAt(now);

    return clientRepository.save(client);
  }

  // ClientService에 추가
  @Transactional
  public ResponseDeleteAdminClientListDto deleteClients(List<UUID> clientIds) throws FireScoutError {
    List<UUID> deletedClientIds = new ArrayList<>();
    List<UUID> failedClientIds = new ArrayList<>();

    if (clientIds == null || clientIds.isEmpty())
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    for (UUID clientId : clientIds) {
      try {
        Client deletedClient = deleteClient(clientId);
        if (deletedClient != null) {
          deletedClientIds.add(clientId);
        } else {
          failedClientIds.add(clientId);
        }
      } catch (FireScoutError e) {
        log.warn("Failed to delete client with ID: {}. Error: {}", clientId, e.getMessage());
        failedClientIds.add(clientId);
      } catch (Exception e) {
        log.error("Unexpected error deleting client with ID: {}. Error: {}", clientId, e.getMessage());
        failedClientIds.add(clientId);
      }
    }

    return new ResponseDeleteAdminClientListDto(deletedClientIds, failedClientIds);
  }

  public Client updateClient(
      UUID clientId,
      String name,
      String description,
      String address,
      Boolean isActive,
      Boolean eventImage,
      Boolean isCommissioningMode,
      Boolean isDemoMode,
      Boolean isFireAlertEnabled,
      CustomerType customerType) throws FireScoutError {

    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    if (name != null && !name.isEmpty()) {
      client.setName(name);
    }

    if (description != null && !description.isEmpty()) {
      client.setDescription(description);
    }

    if (address != null && !address.isEmpty()) {
      client.setAddress(address);
    }

    if (isActive != null) {
      client.setIsActive(isActive);
    }

    if (eventImage != null) {
      client.setEventImage(eventImage);
    }

    if (isCommissioningMode != null) {
      client.setIsCommissioningMode(isCommissioningMode);
    }

    if (isDemoMode != null) {
      client.setIsDemoMode(isDemoMode);
    }

    if (isFireAlertEnabled != null) {
      client.setIsFireAlertEnabled(isFireAlertEnabled);
    }

    // FSIF-1466: SPECIAL_CARE 셋업 비활성화 — customer_type 갱신 요청은 항상 GENERAL 로 고정하고,
    // 기존에 SPECIAL_CARE 로 남은 row 도 수정 시점에 GENERAL 로 self-heal 한다.
    client.setCustomerType(CustomerType.GENERAL);

    return clientRepository.save(client);
  }

  public Boolean isAdminClient(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    if (client.getName().equals("admin")) {
      return true;
    } else {
      return false;
    }
  }

  public Page<ResultGetAdminClientDto> getClientList(
      int page, int size) throws FireScoutError {

    Page<Object[]> clientWithCounts = clientRepository.findClientsWithCounts(
        PageRequest.of(page, size));

    List<ResultGetAdminClientDto> clientList = clientWithCounts.getContent().stream()
        .map(result -> new ResultGetAdminClientDto(
            (Client) result[0], // Client 객체 직접 사용
            (Long) result[1], // userCount
            (Long) result[2] // cameraCount
        ))
        .toList();

    Page<ResultGetAdminClientDto> clientPage = new PageImpl<>(
        clientList, clientWithCounts.getPageable(), clientWithCounts.getTotalElements());

    return clientPage;
  }

  public Boolean checkClientAddress(String address) throws FireScoutError {
    Client client = clientRepository.findByAddressAndIsActiveIsTrueAndIsDeletedFalse(address);

    if (client == null)
      return false;

    Boolean isActive = client.getIsActive();
    return isActive;
  }

  public Integer getClientCount() throws FireScoutError {
    Long clientCount = clientRepository.countByIsDeletedFalse();
    return clientCount.intValue();
  }

  public Page<ResultGetAdminClientDto> getClientsWithOptionalSearch(
      String keyword, int page, int size) throws FireScoutError {

    if (keyword == null || keyword.trim().isEmpty()) {
      return getClientList(page, size);
    }

    String processedKeyword = keyword.trim();
    Page<Object[]> clientWithCounts = clientRepository.searchClientsByDescription(
        processedKeyword, PageRequest.of(page, size));

    List<ResultGetAdminClientDto> clientList = clientWithCounts.getContent().stream()
        .map(result -> new ResultGetAdminClientDto(
            (Client) result[0],
            (Long) result[1],
            (Long) result[2]))
        .toList();

    return new PageImpl<>(
        clientList, clientWithCounts.getPageable(), clientWithCounts.getTotalElements());
  }

  @Deprecated
  public Page<ResultGetAdminClientDto> searchClient(
      String keyword, int page, int size) throws FireScoutError {
    return getClientsWithOptionalSearch(keyword, page, size);
  }
}
