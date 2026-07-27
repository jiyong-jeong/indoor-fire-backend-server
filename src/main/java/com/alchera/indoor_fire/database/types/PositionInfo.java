package com.alchera.indoor_fire.database.types;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PositionInfo {
  private String building;
  private String floor;
  private String detail;

  public PositionInfo() {
    this.building = "0동";
    this.floor = "0층";
    this.detail = "";
  }
}
