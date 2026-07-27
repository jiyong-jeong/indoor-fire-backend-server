package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.HitlStatus;
import com.alchera.indoor_fire.database.types.HitlType;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Entity
@Getter
@Setter
@Table(name = "hitl")
@ToString
public class Hitl {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private HitlStatus status = HitlStatus.PENDING;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private HitlType type = HitlType.NORMAL;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "camera_id", nullable = false)
  private Camera camera;

  @Column(name = "detected_at", nullable = false)
  private LocalDateTime detectedAt;

  @Column(name = "processed_at")
  private LocalDateTime processedAt;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "detect_image_path", length = 255)
  private String detectImagePath;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "hitl_user_id")
  private HitlUser handler;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "event_id")
  private Event event;

  public Hitl() {
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }

  public Hitl(Camera camera, LocalDateTime detectedAt, String detectImagePath) {
    this.camera = camera;
    this.detectedAt = detectedAt;
    this.detectImagePath = detectImagePath;
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }
}