package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.ThresholdChangeSource;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Auto Threshold 적용/변경 이력 (FSIF-1478).
 *
 * 카메라 식별은 내부 UUID(FK) 스냅샷으로 저장하며, 연결이 없는 경우 device/client id 는 NULL 을 허용한다.
 * 원본(카메라/디바이스/고객사) 삭제와 무관하게 이력을 무기한 보존한다.
 */
@Entity
@Getter
@Setter
@Table(name = "auto_threshold_history")
public class AutoThresholdHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "camera_id")
  private UUID cameraId;

  @Column(name = "device_id")
  private UUID deviceId;

  @Column(name = "client_id")
  private UUID clientId;

  @Column(name = "camera_name", length = 255)
  private String cameraName;

  @Column(name = "before_threshold")
  private Double beforeThreshold;

  @Column(name = "after_threshold", nullable = false)
  private Double afterThreshold;

  @Enumerated(EnumType.STRING)
  @Column(name = "change_source", nullable = false, length = 20)
  private ThresholdChangeSource changeSource;

  @Column(name = "reached_max", nullable = false)
  private Boolean reachedMax = false;

  @Column(name = "adjusted_at", nullable = false)
  private LocalDateTime adjustedAt;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
  }
}
