package com.alchera.indoor_fire.dto.response.external.client;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetClientCheckDto extends BaseResponse {
  private Boolean isExist;
}
