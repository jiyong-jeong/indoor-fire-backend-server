package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "disconnected_camera")
@Getter
@Setter
@ToString
@NoArgsConstructor
public class DisconnectedCamera {
  
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "device_monitoring_id", nullable = false)
  private DeviceMonitoring deviceMonitoring;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "camera_id", nullable = false)
  private Camera camera;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "device_id", nullable = false)
  private Device device;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
  }

  public DisconnectedCamera(DeviceMonitoring deviceMonitoring, Camera camera, Device device) {
    this.deviceMonitoring = deviceMonitoring;
    this.camera = camera;
    this.device = device;
    this.createdAt = LocalDateTime.now();
  }
}