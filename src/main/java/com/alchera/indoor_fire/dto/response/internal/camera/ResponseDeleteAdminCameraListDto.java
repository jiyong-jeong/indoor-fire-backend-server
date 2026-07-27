package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.List;
import java.util.UUID;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminCameraListDto extends BaseResponse {
  private List<UUID> deletedCameraIds;
  private List<UUID> failedCameraIds;
  private int totalRequested;
  private int successCount;
  private int failedCount;

  public ResponseDeleteAdminCameraListDto() {
  }

  public ResponseDeleteAdminCameraListDto(List<UUID> deletedCameraIds, List<UUID> failedCameraIds) {
    this.deletedCameraIds = deletedCameraIds;
    this.failedCameraIds = failedCameraIds;
    this.totalRequested = deletedCameraIds.size() + failedCameraIds.size();
    this.successCount = deletedCameraIds.size();
    this.failedCount = failedCameraIds.size();
  }

}
