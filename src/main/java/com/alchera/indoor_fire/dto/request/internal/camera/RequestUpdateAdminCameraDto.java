package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateAdminCameraDto {
  @Schema(description = "Camera 정보 ID", example = "1")
  @NotNull
  private UUID id;

  @Schema(description = "Camera 상태", example = "true")
  private Boolean status;

  @Schema(description = "Camera 이름", example = "카메라1")
  private String name;

  @Schema(description = "Camera 설명", example = "카메라1 설명")
  private String description;

  @Schema(description = "네트워크 정보")
  private NetworkInfo networkInfo;

  @Schema(description = "위치 정보")
  private PositionInfo positionInfo;

  @Schema(description = "스트리밍 정보")
  private StreamingInfo streamingInfo;

  @Schema(description = "비디오 정보")
  private VideoInfo videoInfo;

  @Schema(description = "디바이스 ID (카메라가 속할 디바이스 변경 시 사용)")
  private UUID deviceId;

  @Schema(description = "카메라 타입", example = "NORMAL", allowableValues = { "NORMAL", "FISHEYE", "DEWARPED_FISHEYE" })
  private CameraType type;

  @Schema(description = "이벤트 임계값", example = "0.1")
  private Double eventThreshold;

  @Schema(description = "자동 임계값 조정 기능 활성화 여부", example = "false")
  private Boolean isAutoThresholdAdjustment;

  @Schema(description = "화재/연기 감지 이벤트 활성화 여부 (통합 운용, off 시 AI Box 동기화에서 필터링)", example = "true")
  private Boolean cameraIsInference;
}
