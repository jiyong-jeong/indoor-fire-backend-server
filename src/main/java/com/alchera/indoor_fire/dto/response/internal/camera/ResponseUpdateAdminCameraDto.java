package com.alchera.indoor_fire.dto.response.internal.camera;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseUpdateAdminCameraDto extends BaseResponse {
  private UUID uuid;
  private String id;
  private String clientId;
  private Boolean status;
  private String name;
  private String description;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private NetworkInfo networkInfo;
  private PositionInfo positionInfo;
  private StreamingInfo streamingInfo;
  private VideoInfo videoInfo;
  private Double eventThreshold;
  private CameraType type;
  private Boolean cameraIsInference;

  public ResponseUpdateAdminCameraDto(Camera camera) {
    this.uuid = camera.getId();
    this.id = ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt());
    this.clientId = camera.getDevice().getClient().getId().toString();
    this.status = camera.getStatus();
    this.name = camera.getName();
    this.description = camera.getDescription();
    this.createdAt = camera.getCreatedAt();
    this.updatedAt = camera.getUpdatedAt();
    this.networkInfo = camera.getNetworkInfo();
    this.positionInfo = camera.getPositionInfo();
    this.streamingInfo = camera.getStreamingInfo();
    this.videoInfo = camera.getVideoInfo();
    this.eventThreshold = camera.getEventThreshold();
    this.type = camera.getType();
    this.cameraIsInference = camera.getIsInference();
  }
}
