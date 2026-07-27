package com.alchera.indoor_fire.dto.response.internal.device;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseCreateDeviceTokenDto extends BaseResponse {
  private String token;
}