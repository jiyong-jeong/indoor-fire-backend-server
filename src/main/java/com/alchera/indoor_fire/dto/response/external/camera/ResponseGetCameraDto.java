package com.alchera.indoor_fire.dto.response.external.camera;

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
public class ResponseGetCameraDto extends BaseResponse {
  UUID uuid;
  String id;
  String name;
  Boolean status;
  LocalDateTime createdAt;
  PositionInfo positionInfo;
  NetworkInfo networkInfo;
  StreamingInfo streamingInfo;
  VideoInfo videoInfo;
  String recentImagePath;
  Double eventThreshold;
  CameraType type;

  public ResponseGetCameraDto(Camera camera) {
    this.uuid = camera.getId();
    this.id = ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt());
    this.name = camera.getName();
    this.status = camera.getStatus();
    this.createdAt = camera.getCreatedAt();
    this.positionInfo = camera.getPositionInfo();
    this.networkInfo = camera.getNetworkInfo();
    this.streamingInfo = camera.getStreamingInfo();
    this.videoInfo = camera.getVideoInfo();
    this.recentImagePath = camera.getRecentImagePath();
    this.eventThreshold = camera.getEventThreshold();
    this.type = camera.getType();
  }
}
