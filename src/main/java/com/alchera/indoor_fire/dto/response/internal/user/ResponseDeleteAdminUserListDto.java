package com.alchera.indoor_fire.dto.response.internal.user;

import java.util.List;
import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminUserListDto extends BaseResponse {
  private List<UUID> deletedUserIds;
  private List<UUID> failedUserIds;
  private int totalRequested;
  private int successCount;
  private int failedCount;

  public ResponseDeleteAdminUserListDto() {
  }

  public ResponseDeleteAdminUserListDto(List<UUID> deletedUserIds, List<UUID> failedUserIds) {
    this.deletedUserIds = deletedUserIds;
    this.failedUserIds = failedUserIds;
    this.totalRequested = deletedUserIds.size() + failedUserIds.size();
    this.successCount = deletedUserIds.size();
    this.failedCount = failedUserIds.size();
  }
}
