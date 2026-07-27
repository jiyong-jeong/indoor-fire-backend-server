package com.alchera.indoor_fire.dto.report;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DeviceResourceStatusListResponseDto {

  private Summary summary;
  private List<DeviceResourceStatusDto> items;

  @Getter
  @Builder
  @AllArgsConstructor
  @NoArgsConstructor
  public static class Summary {
    private int totalDevices;
    private int normalCount;
    private int cautionCount;
    private int warningCount;
  }
}
