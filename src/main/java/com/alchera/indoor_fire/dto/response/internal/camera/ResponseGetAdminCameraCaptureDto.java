package com.alchera.indoor_fire.dto.response.internal.camera;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminCameraCaptureDto extends BaseResponse {
  private String base64Image;
}
