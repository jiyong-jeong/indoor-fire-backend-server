package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import com.alchera.indoor_fire.database.types.ServiceTarget;

@Entity
@Getter
@Setter
@Table(name = "device_update_history")
public class DeviceUpdateHistory {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "device_id", nullable = false)
  private Device device;

  @Column(name = "service_target", nullable = false)
  @Enumerated
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private ServiceTarget serviceTarget;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "completed_at")
  private LocalDateTime completedAt;

  @Column(name = "last_version", length = 100)
  private String lastVersion;

  @Column(name = "updated_version", length = 100)
  private String updatedVersion;

  @Column(name = "result")
  private Boolean result;

  @Column(name = "description", columnDefinition = "TEXT")
  private String description;
}