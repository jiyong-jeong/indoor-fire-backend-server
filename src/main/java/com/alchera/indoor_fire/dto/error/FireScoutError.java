package com.alchera.indoor_fire.dto.error;

import com.alchera.indoor_fire.config.version.VersionHolder;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FireScoutError extends Exception {
  private final BaseResponseEnumCode code;
  private String version;

  public BaseResponseEnumCode getCode() {
    return code;
  }

  public FireScoutError(BaseResponseEnumCode responseCode) {
    super(responseCode.getMessage());
    this.code = responseCode;
    this.version = VersionHolder.getVersion();

  }

  public FireScoutError(BaseResponseEnumCode code, String message) {
    super(message);
    this.code = code;
    this.version = VersionHolder.getVersion();
  }

  public FireScoutError(BaseResponseEnumCode code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
    this.version = VersionHolder.getVersion();
  }

}
