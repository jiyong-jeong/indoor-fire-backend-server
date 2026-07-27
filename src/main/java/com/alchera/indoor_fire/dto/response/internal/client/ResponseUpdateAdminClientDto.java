package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.UUID;
import java.time.LocalDateTime;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseUpdateAdminClientDto extends BaseResponse {
  private UUID id;
  private String name;
  private String description;
  private String createdAt;
  private String updatedAt;
  private String address;
  private Boolean isActive;
  private Boolean eventImage;
  private Boolean isCommissioningMode;
  private Boolean isDemoMode;
  private Boolean isFireAlertEnabled;
  private String zipCode;
  private CustomerType customerType;
  private LocalDateTime aiboxInstalledAt;
  private LocalDateTime openBetaStartedAt;
  private LocalDateTime releasedAt;
  private LocalDateTime monitoringStartedAt;
  private Boolean isDeleted;
  private LocalDateTime deletedAt;

  public ResponseUpdateAdminClientDto(Client Client) {
    this.id = Client.getId();
    this.name = Client.getName();
    this.description = Client.getDescription();
    this.createdAt = Client.getCreatedAt().toString();
    this.updatedAt = Client.getUpdatedAt().toString();
    this.address = Client.getAddress();
    this.isActive = Client.getIsActive();
    this.eventImage = Client.getEventImage();
    this.isCommissioningMode = Client.getIsCommissioningMode();
    this.isDemoMode = Client.getIsDemoMode();
    this.isFireAlertEnabled = Client.getIsFireAlertEnabled();
    this.zipCode = Client.getZipCode();
    this.aiboxInstalledAt = Client.getAiboxInstalledAt();
    this.openBetaStartedAt = Client.getOpenBetaStartedAt();
    this.releasedAt = Client.getReleasedAt();
    this.monitoringStartedAt = Client.getMonitoringStartedAt();
    this.isDeleted = Client.getIsDeleted();
    this.deletedAt = Client.getDeletedAt();
    this.customerType = Client.getCustomerType();
  }
}