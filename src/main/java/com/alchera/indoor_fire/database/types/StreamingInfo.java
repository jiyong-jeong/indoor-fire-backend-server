package com.alchera.indoor_fire.database.types;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StreamingInfo {
  private String url;
  private String protocol;

  public StreamingInfo() {
    this.url = "";
    this.protocol = "RTSP";
  }
}
