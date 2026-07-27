package com.alchera.indoor_fire.database.custom;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Getter
@Setter
@Slf4j
public class CameraWithRecentEventDto {
  private UUID id;
  private Boolean isDemoMode;
  private Device device;
  private Boolean status;
  private String name;
  private String description;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private PositionInfo positionInfo;
  private NetworkInfo networkInfo;
  private StreamingInfo streamingInfo;
  private VideoInfo videoInfo;
  private String recentImagePath;
  private CameraType type;
  private RecentEventDto recentEvent;

  public CameraWithRecentEventDto(Camera camera) {
    this.id = camera.getId();
    this.device = camera.getDevice();
    this.status = camera.getStatus();
    this.name = camera.getName();
    this.description = camera.getDescription();
    this.createdAt = camera.getCreatedAt();
    this.updatedAt = camera.getUpdatedAt();
    this.positionInfo = camera.getPositionInfo();
    this.networkInfo = camera.getNetworkInfo();
    this.streamingInfo = camera.getStreamingInfo();
    this.videoInfo = camera.getVideoInfo();
    this.isDemoMode = camera.getIsDemoMode();
    this.recentImagePath = camera.getRecentImagePath();
    this.type = camera.getType();
    if (camera.getRecentEvent() == null) {
      return;
    }
    this.recentEvent = new RecentEventDto(camera.getRecentEvent());

  }

  // 새로운 생성자: JPA 쿼리에서 개별 필드를 명시적으로 전달받기 위함
  public CameraWithRecentEventDto(
      UUID id, 
      Boolean isDemoMode,
      Device device, 
      Boolean status, 
      String name, 
      String description,
      LocalDateTime createdAt, 
      LocalDateTime updatedAt, 
      PositionInfo positionInfo,
      NetworkInfo networkInfo, 
      StreamingInfo streamingInfo, 
      VideoInfo videoInfo,
      String recentImagePath,
      CameraType type,
      com.alchera.indoor_fire.database.entity.Event recentEvent) {
    
    this.id = id;
    this.isDemoMode = isDemoMode;
    this.device = device;
    this.status = status;
    this.name = name;
    this.description = description;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.positionInfo = positionInfo;
    this.networkInfo = networkInfo;
    this.streamingInfo = streamingInfo;
    this.videoInfo = videoInfo;
    this.recentImagePath = recentImagePath;
    this.type = type;
    
    if (recentEvent != null) {
      this.recentEvent = new RecentEventDto(recentEvent);
    }
  }

  public Camera getCamera() {
    Camera camera = new Camera();
    camera.setId(this.id);
    camera.setDevice(this.device);
    camera.setStatus(this.status);
    camera.setName(this.name);
    camera.setDescription(this.description);
    camera.setCreatedAt(this.createdAt);
    camera.setUpdatedAt(this.updatedAt);
    camera.setPositionInfo(this.positionInfo);
    camera.setNetworkInfo(this.networkInfo);
    camera.setStreamingInfo(this.streamingInfo);
    camera.setVideoInfo(this.videoInfo);
    camera.setRecentImagePath(this.recentImagePath);
    camera.setIsDemoMode(this.isDemoMode);
    camera.setType(this.type != null ? this.type : CameraType.NORMAL);
    if (this.recentEvent == null) {
      return camera;
    }
    camera.setRecentEvent(this.recentEvent.getEvent());

    return camera;
  }
}
