package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.CameraType;
import com.alchera.indoor_fire.database.types.NetworkInfo;
import com.alchera.indoor_fire.database.types.PositionInfo;
import com.alchera.indoor_fire.database.types.StreamingInfo;
import com.alchera.indoor_fire.database.types.VideoInfo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "camera")
@Getter
@Setter
@ToString
public class Camera {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "device_id", nullable = true)
  private Device device;

  @Column(name = "status", nullable = false)
  private Boolean status;

  @Column(name = "name", nullable = false)
  private String name;

  @Column(name = "description", length = 255)
  private String description;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "position", columnDefinition = "jsonb")
  @JdbcTypeCode(SqlTypes.JSON)
  private PositionInfo positionInfo;

  @Column(name = "network", columnDefinition = "jsonb")
  @JdbcTypeCode(SqlTypes.JSON)
  private NetworkInfo networkInfo;

  @Column(name = "streaming", columnDefinition = "jsonb")
  @JdbcTypeCode(SqlTypes.JSON)
  private StreamingInfo streamingInfo;

  @Column(name = "video", columnDefinition = "jsonb")
  @JdbcTypeCode(SqlTypes.JSON)
  private VideoInfo videoInfo;

  @Column(name = "recent_image_path", nullable = true)
  private String recentImagePath;

  public Camera() {
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "recent_event_id")
  private Event recentEvent;

  @Column(name = "is_active", nullable = false)
  private Boolean isActive = true;

  @Column(name = "event_threshold", nullable = false)
  private Double eventThreshold = 0.1;

  @Column(name = "is_deleted", nullable = false)
  private Boolean isDeleted = false;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  @Column(name = "is_demo_mode", nullable = false)
  private Boolean isDemoMode = false;

  @Column(name = "last_processed_at")
  private LocalDateTime lastProcessedAt;

  @Column(name = "type", nullable = false)
  @Enumerated(EnumType.STRING)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private CameraType type = CameraType.NORMAL;

  @Column(name = "is_auto_threshold_adjustment", nullable = false)
  private Boolean isAutoThresholdAdjustment = true;

  // 카메라별 화재/연기 감지 이벤트 활성화 여부. fire·smoke 를 분리하지 않고 하나로 통합 운용한다.
  // false 면 AI Box 동기화 응답에서 필터링되어 감지가 이벤트/추론 이력으로 이어지지 않는다. (FSIF-1469)
  @Column(name = "is_inference", nullable = false)
  private Boolean isInference = true;
}
