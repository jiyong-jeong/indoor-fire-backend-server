package com.alchera.indoor_fire.dto.response.internal.device;

import java.util.List;
import java.util.UUID;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminDeviceListDto extends BaseResponse {
  private List<UUID> deletedDeviceIds;
  private List<UUID> failedDeviceIds;
  private int totalRequested;
  private int successCount;
  private int failedCount;

  public ResponseDeleteAdminDeviceListDto() {
  }

  public ResponseDeleteAdminDeviceListDto(List<UUID> deletedDeviceIds, List<UUID> failedDeviceIds) {
    this.deletedDeviceIds = deletedDeviceIds;
    this.failedDeviceIds = failedDeviceIds;
    this.totalRequested = deletedDeviceIds.size() + failedDeviceIds.size();
    this.successCount = deletedDeviceIds.size();
    this.failedCount = failedDeviceIds.size();
  }

}