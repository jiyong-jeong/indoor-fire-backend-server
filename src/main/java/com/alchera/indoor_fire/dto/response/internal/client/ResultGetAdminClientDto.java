package com.alchera.indoor_fire.dto.response.internal.client;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CustomerType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResultGetAdminClientDto {
  private UUID uuid;
  private String name;
  private String description;
  private String address;
  private Integer userCount;
  private Integer cameraCount;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private Boolean isActive;
  private Boolean eventImage;
  private Boolean isCommissioningMode;
  private Boolean isDemoMode;
  private Boolean isFireAlertEnabled;
  private String zipCode;
  private LocalDateTime aiboxInstalledAt;
  private LocalDateTime openBetaStartedAt;
  private LocalDateTime releasedAt;
  private LocalDateTime monitoringStartedAt;
  private Boolean isDeleted;
  private LocalDateTime deletedAt;
  private CustomerType customerType;

  public ResultGetAdminClientDto() {
  }

  public ResultGetAdminClientDto(Client client, Long userCount, Long cameraCount) {
    this.uuid = client.getId();
    this.name = client.getName();
    this.description = client.getDescription();
    this.address = client.getAddress();
    this.createdAt = client.getCreatedAt();
    this.updatedAt = client.getUpdatedAt();
    this.userCount = userCount.intValue();
    this.cameraCount = cameraCount.intValue();
    this.isActive = client.getIsActive();
    this.eventImage = client.getEventImage();
    this.isCommissioningMode = client.getIsCommissioningMode();
    this.isDemoMode = client.getIsDemoMode();
    this.isFireAlertEnabled = client.getIsFireAlertEnabled();
    this.zipCode = client.getZipCode();
    this.aiboxInstalledAt = client.getAiboxInstalledAt();
    this.openBetaStartedAt = client.getOpenBetaStartedAt();
    this.releasedAt = client.getReleasedAt();
    this.monitoringStartedAt = client.getMonitoringStartedAt();
    this.isDeleted = client.getIsDeleted();
    this.deletedAt = client.getDeletedAt();
    this.customerType = client.getCustomerType();
  }

  public ResultGetAdminClientDto(UUID uuid, String name, String description, String address, Long userCount,
      Long cameraCount, LocalDateTime createdAt, LocalDateTime updatedAt) {
    this.uuid = uuid;
    this.name = name;
    this.description = description;
    this.address = address;
    this.userCount = userCount.intValue();
    this.cameraCount = cameraCount.intValue();
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.isActive = true;
  }
}
