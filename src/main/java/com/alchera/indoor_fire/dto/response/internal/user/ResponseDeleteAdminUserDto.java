package com.alchera.indoor_fire.dto.response.internal.user;

import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminUserDto extends BaseResponse {
  private UUID id;
}
