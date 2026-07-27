package com.alchera.indoor_fire.dto.response.internal.user;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminUserCheckDto extends BaseResponse {
  private Boolean isExist;
}
