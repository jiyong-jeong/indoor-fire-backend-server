package com.alchera.indoor_fire.dto.response.internal.camera;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;
import com.alchera.indoor_fire.util.response.ResponseIdParserUtil;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

@Getter
@Setter
@ToString
@Slf4j
public class ResultCreateAdminCameraDto {
  private UUID uuid;
  private String id;
  private String accountId;
  private Boolean status;
  private String name;
  private String description;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  // 입력되는 데이터가 형태가 불분명한 json 객체일 경우,
  // 아래와 같이 객체를 생성하여 데이터를 입력받을 수 있다.
  private NetworkInfo networkInfo;
  private PositionInfo positionInfo;
  private StreamingInfo streamingInfo;
  private VideoInfo videoInfo;
  private CameraType type;

  public ResultCreateAdminCameraDto(Camera camera) {
    this.uuid = camera.getId();
    this.id = ResponseIdParserUtil.parseCameraId(camera.getId(), camera.getCreatedAt());
    this.accountId = camera.getDevice().getId().toString();
    this.status = camera.getStatus();
    this.name = camera.getName();
    this.description = camera.getDescription();
    this.createdAt = camera.getCreatedAt();
    this.updatedAt = camera.getUpdatedAt();
    this.networkInfo = camera.getNetworkInfo();
    this.positionInfo = camera.getPositionInfo();
    this.streamingInfo = camera.getStreamingInfo();
    this.videoInfo = camera.getVideoInfo();
    this.type = camera.getType();
  }
}
