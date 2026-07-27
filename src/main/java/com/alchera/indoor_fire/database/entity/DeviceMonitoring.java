package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "device_monitoring")
@Getter
@Setter
@ToString
public class DeviceMonitoring {
  
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "device_id", nullable = false)
  private Device device;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "avg_frame_capture_success_rate", columnDefinition = "NUMERIC(5,2)")
  private Double avgFrameCaptureSuccessRate;

  @Column(name = "avg_processing_time_ms")
  private Double avgProcessingTimeMs;

  @Column(name = "camera_disconnected_count")
  private Integer cameraDisconnectedCount;

  @Column(name = "avg_fire_detection_time_ms")
  private Double avgFireDetectionTimeMs;

  @Column(name = "avg_anonymization_time_ms")
  private Double avgAnonymizationTimeMs;

  @Column(name = "total_successful_captures")
  private Integer totalSuccessfulCaptures;

  @Column(name = "total_cameras_monitored")
  private Integer totalCamerasMonitored;

  @Column(name = "total_processed_frames")
  private Integer totalProcessedFrames;

  @Column(name = "total_capture_attempts")
  private Integer totalCaptureAttempts;

  @Column(name = "total_duplicate_images")
  private Integer totalDuplicateImages;

  @Column(name = "total_filtered_by_size")
  private Integer totalFilteredBySize;

  @Column(name = "avg_filtering_rate", columnDefinition = "NUMERIC(5,2)")
  private Double avgFilteringRate;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
  }

  public DeviceMonitoring() {
    this.createdAt = LocalDateTime.now();
  }

  public DeviceMonitoring(Device device) {
    this();
    this.device = device;
  }
}