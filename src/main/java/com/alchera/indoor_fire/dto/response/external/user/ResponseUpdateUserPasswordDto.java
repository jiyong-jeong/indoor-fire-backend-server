package com.alchera.indoor_fire.dto.response.external.user;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseUpdateUserPasswordDto extends BaseResponse {
  private Boolean isUpdated;

  public ResponseUpdateUserPasswordDto() {
    isUpdated = false;
  }
}
