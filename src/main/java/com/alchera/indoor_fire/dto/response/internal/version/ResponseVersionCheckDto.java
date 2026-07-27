package com.alchera.indoor_fire.dto.response.internal.version;

import java.util.List;

import com.alchera.indoor_fire.dto.internal.VersionCheckResultDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseVersionCheckDto extends BaseResponse {
  private List<VersionCheckResultDto> results;
  private int totalChecked;
  private long outdatedCount;
  
  public ResponseVersionCheckDto() {
    super();
  }
}