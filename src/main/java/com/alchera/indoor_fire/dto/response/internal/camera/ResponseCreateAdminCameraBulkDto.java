package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseCreateAdminCameraBulkDto extends BaseResponse {
  private List<ResultCreateAdminCameraDto> successfulCameras;
  private List<CameraValidationResult> validRows;
  private List<CameraValidationResult> invalidRows;
  private int totalRows;
  private int validCount;
  private int invalidCount;
  private int successCount;
}
