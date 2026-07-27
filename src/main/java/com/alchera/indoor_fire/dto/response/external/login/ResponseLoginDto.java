package com.alchera.indoor_fire.dto.response.external.login;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseLoginDto extends BaseResponse {
  private String token;
}
