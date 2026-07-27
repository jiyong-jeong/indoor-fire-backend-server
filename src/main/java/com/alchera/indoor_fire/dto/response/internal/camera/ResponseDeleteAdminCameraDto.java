package com.alchera.indoor_fire.dto.response.internal.camera;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseDeleteAdminCameraDto extends BaseResponse {
  private UUID uuid;
  private String id;

  public ResponseDeleteAdminCameraDto(UUID uuid, LocalDateTime createdAt) {
    this.uuid = uuid;
    this.id = ResponseIdParserUtil.parseCameraId(uuid, createdAt);
  }
}
