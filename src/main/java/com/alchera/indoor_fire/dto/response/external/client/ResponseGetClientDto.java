package com.alchera.indoor_fire.dto.response.external.client;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetClientDto extends BaseResponse {

  private UUID id;
  private String name;
  private String description;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private String address;
  private Boolean isActive;
  private String zipCode;
  private LocalDateTime aiboxInstalledAt;
  private LocalDateTime openBetaStartedAt;
  private LocalDateTime releasedAt;
  private LocalDateTime monitoringStartedAt;
  private Boolean isDeleted;
  private LocalDateTime deletedAt;
  private Boolean eventImage;
  private Boolean isCommissioningMode;
  private Boolean isDemoMode;
  private Boolean isFireAlertEnabled;
  private CustomerType customerType;

  public ResponseGetClientDto() {
  }

  public ResponseGetClientDto(Client client) {
    this.id = client.getId();
    this.name = client.getName();
    this.description = client.getDescription();
    this.createdAt = client.getCreatedAt();
    this.updatedAt = client.getUpdatedAt();
    this.isActive = client.getIsActive();
    this.address = client.getAddress();
    this.zipCode = client.getZipCode();
    this.aiboxInstalledAt = client.getAiboxInstalledAt();
    this.openBetaStartedAt = client.getOpenBetaStartedAt();
    this.releasedAt = client.getReleasedAt();
    this.monitoringStartedAt = client.getMonitoringStartedAt();
    this.isDeleted = client.getIsDeleted();
    this.deletedAt = client.getDeletedAt();
    this.eventImage = client.getEventImage();
    this.isCommissioningMode = client.getIsCommissioningMode();
    this.isDemoMode = client.getIsDemoMode();
    this.isFireAlertEnabled = client.getIsFireAlertEnabled();
    this.customerType = client.getCustomerType();
  }
}
