package com.alchera.indoor_fire.database.types;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VideoInfo {
  private String resolution;
  private String frameRate;

  public VideoInfo() {
    this.resolution = "";
    this.frameRate = "";
  }
}
