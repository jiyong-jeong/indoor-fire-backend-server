package com.alchera.indoor_fire.database.types;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NetworkInfo {
  private String ipAddress;
  private Integer port;
  private String url;

  public NetworkInfo() {
    this.ipAddress = "";
    this.port = null;
    this.url = "";
  }
}
