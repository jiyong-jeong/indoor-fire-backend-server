package com.alchera.indoor_fire.config.version;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class VersionHolder {

  private static String version;

  @Value("${spring.application.version}")
  public void setVersion(String version) {
    VersionHolder.version = version;
  }

  public static String getVersion() {
    return version;
  }
}
