package com.alchera.indoor_fire.dto.response.common;

import com.alchera.indoor_fire.config.version.VersionHolder;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BaseResponse {
  private String version;
  private BaseResponseEnumCode code;

  public BaseResponse() {
    this.version = VersionHolder.getVersion();
    this.code = BaseResponseEnumCode.SUCCESS;
  }
}
