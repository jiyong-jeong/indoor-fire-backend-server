package com.alchera.indoor_fire.dto.response.external.camera;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseRegisterCameraImageDto extends BaseResponse {
  private String imagePath;

  public ResponseRegisterCameraImageDto(String imagePath) {
    this.imagePath = imagePath;
  }

  public ResponseRegisterCameraImageDto() {
    super();
  }
}
