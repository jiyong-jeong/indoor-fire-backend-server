package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.List;
import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminClientListDto extends BaseResponse {
  private List<UUID> deletedClientIds;
  private List<UUID> failedClientIds;
  private int totalRequested;
  private int successCount;
  private int failedCount;

  public ResponseDeleteAdminClientListDto() {
  }

  public ResponseDeleteAdminClientListDto(List<UUID> deletedClientIds, List<UUID> failedClientIds) {
    this.deletedClientIds = deletedClientIds;
    this.failedClientIds = failedClientIds;
    this.totalRequested = deletedClientIds.size() + failedClientIds.size();
    this.successCount = deletedClientIds.size();
    this.failedCount = failedClientIds.size();
  }
}
