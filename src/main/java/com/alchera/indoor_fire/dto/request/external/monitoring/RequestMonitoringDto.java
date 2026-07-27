package com.alchera.indoor_fire.dto.request.external.monitoring;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
public class RequestMonitoringDto {

  @Schema(description = "수집 시간", example = "2024-12-18T10:30:00")
  @NotNull
  private LocalDateTime timestamp;

  @Schema(description = "하루 평균 프레임 캡쳐 성공률 (%)", example = "95.5")
  @DecimalMin("0.0")
  @DecimalMax("100.0")
  private Double avgFrameCaptureSuccessRate;

  @Schema(description = "하루 평균 처리 시간 (ms)", example = "150.75")
  @DecimalMin("0.0")
  private Double avgProcessingTimeMs;

  @Schema(description = "연결 끊긴 카메라 목록 (UUID)", example = "[\"123e4567-e89b-12d3-a456-426614174000\", \"987fcdeb-51a2-43d1-b456-789012345678\"]")
  private List<UUID> cameras;

  @Schema(description = "하루 동안 평균 화재 감지 처리 시간 (ms)", example = "85.3")
  @DecimalMin("0.0")
  private Double avgFireDetectionTimeMs;

  @Schema(description = "하루 동안 평균 비식별화 처리 시간 (ms)", example = "120.8")
  @DecimalMin("0.0")
  private Double avgAnonymizationTimeMs;

  @Schema(description = "AI Box 버전", example = "v1.0.0")
  @JsonProperty("ai_box_version")
  private String aiBoxVersion;

  @Schema(description = "Detection API 버전", example = "v2.3.1")
  @JsonProperty("detection_api_version")
  private String detectionApiVersion;

  // Additional metrics that were missing
  @JsonProperty("additional_metrics")
  private AdditionalMetrics additionalMetrics;

  @Getter
  @Setter
  @NoArgsConstructor
  @AllArgsConstructor
  public static class AdditionalMetrics {
    @JsonProperty("total_successful_captures")
    private Integer totalSuccessfulCaptures;

    @JsonProperty("total_cameras_monitored")
    private Integer totalCamerasMonitored;

    @JsonProperty("total_processed_frames")
    private Integer totalProcessedFrames;

    @JsonProperty("total_capture_attempts")
    private Integer totalCaptureAttempts;

    @JsonProperty("total_duplicate_images")
    private Integer totalDuplicateImages;

    @JsonProperty("total_filtered_by_size")
    private Integer totalFilteredBySize;

    @JsonProperty("avg_filtering_rate")
    private Double avgFilteringRate;

    @JsonProperty("camera_stats")
    private Map<String, CameraStats> cameraStats;
  }

  @Getter
  @Setter
  @NoArgsConstructor
  @AllArgsConstructor
  public static class CameraStats {
    @JsonProperty("capture_attempts")
    private Integer captureAttempts;

    @JsonProperty("successful_captures")
    private Integer successfulCaptures;

    @JsonProperty("duplicate_images")
    private Integer duplicateImages;

    @JsonProperty("filtered_by_size")
    private Integer filteredBySize;

    @JsonProperty("processed_frames")
    private Integer processedFrames;

    @JsonProperty("avg_processing_time_ms")
    private Double avgProcessingTimeMs;

    @JsonProperty("fire_detection_time_ms")
    private Double fireDetectionTimeMs;

    @JsonProperty("anonymization_time_ms")
    private Double anonymizationTimeMs;
  }

}