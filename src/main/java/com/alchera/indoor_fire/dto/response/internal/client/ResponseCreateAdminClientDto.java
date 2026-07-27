package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseCreateAdminClientDto extends BaseResponse {
  private UUID id;
  private String name;
  private String description;
  private String createdAt;
  private String updatedAt;
  private String address;
  private Boolean eventImage;
  private Boolean isCommissioningMode;
  private Boolean isDemoMode;
  private Boolean isFireAlertEnabled;
  private CustomerType customerType;

  public ResponseCreateAdminClientDto(Client Client, Object device) {
    this.id = Client.getId();
    this.name = Client.getName();
    this.description = Client.getDescription();
    this.createdAt = Client.getCreatedAt().toString();
    this.updatedAt = Client.getUpdatedAt().toString();
    this.address = Client.getAddress();
    this.eventImage = Client.getEventImage();
    this.isCommissioningMode = Client.getIsCommissioningMode();
    this.isDemoMode = Client.getIsDemoMode();
    this.isFireAlertEnabled = Client.getIsFireAlertEnabled();
    this.customerType = Client.getCustomerType();
  }
}
