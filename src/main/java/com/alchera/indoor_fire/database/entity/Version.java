package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.ServiceTarget;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "versions")
@Getter
@Setter
@ToString
public class Version {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "version", nullable = false, length = 100)
  private String version;

  @Enumerated(EnumType.STRING)
  @Column(name = "service_target", nullable = false)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private ServiceTarget serviceTarget;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "fire_threshold")
  private Float fireThreshold;

  @Column(name = "smoke_threshold")
  private Float smokeThreshold;

  @Column(name = "person_threshold")
  private Float personThreshold;

  @Column(name = "plate_threshold")
  private Float plateThreshold;

  public Version() {
    this.createdAt = LocalDateTime.now();
  }
}