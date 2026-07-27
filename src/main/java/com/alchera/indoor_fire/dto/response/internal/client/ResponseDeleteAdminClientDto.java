package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminClientDto extends BaseResponse {
  private UUID uuid;

  public ResponseDeleteAdminClientDto() {
  }

  public ResponseDeleteAdminClientDto(UUID uuid) {
    this.uuid = uuid;
  }
}
