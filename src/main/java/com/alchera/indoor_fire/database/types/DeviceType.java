package com.alchera.indoor_fire.database.types;

/*
 * -- 먼저 기존의 device_type을 삭제합니다 (만약 이미 생성했다면)
DROP TYPE IF EXISTS device_type;

-- 새로운 device_type ENUM을 생성합니다
CREATE TYPE device_type AS ENUM ('WEB', 'ANDROID', 'IOS');
 */
public enum DeviceType {
  WEB("WEB"),
  ANDROID("ANDROID"),
  IOS("IOS");

  private final String value;

  DeviceType(String value) {
    this.value = name();
  }

  public String getValue() {
    return value;
  }

}
