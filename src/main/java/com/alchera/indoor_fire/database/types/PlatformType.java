package com.alchera.indoor_fire.database.types;

import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

public enum PlatformType {
  WEB("WEB"),
  APP("APP");

  private final String value;

  PlatformType(String value) {
    this.value = name();
  }

  public String getValue() {
    return value;
  }

  public static PlatformType fromValue(String value) throws FireScoutError {
    for (PlatformType type : PlatformType.values()) {
      if (type.value.equalsIgnoreCase(value)) {
        return type;
      }
    }
    throw new FireScoutError(BaseResponseEnumCode.CODE_09);
  }
}
