package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "event")
public class Event {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "device_id", nullable = true)
  private Device device;

  @ManyToOne
  @JoinColumn(name = "camera_id", nullable = true)
  private Camera camera;

  @Column(name = "event_time", nullable = false)
  private LocalDateTime eventTime;

  @Column(name = "image_path", nullable = true)
  private String imagePath;

  @Column(name = "is_visible", nullable = false)
  private Boolean isVisible = true;

  @Column(name = "is_commissioning_mode", nullable = false)
  private Boolean isCommissioningMode = false;

  /** 이벤트 생성 시점의 데모(시연) 모드 여부 — 클라이언트 AND 카메라 데모 모드 */
  @Column(name = "is_demo_mode", nullable = false)
  private Boolean isDemoMode = false;
}
