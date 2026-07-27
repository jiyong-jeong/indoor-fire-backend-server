package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.types.CustomerType;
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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Entity
@Getter
@Setter
@Table(name = "client", uniqueConstraints = {
    @UniqueConstraint(columnNames = { "name" })
})
@ToString
public class Client {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "name", nullable = false, unique = true)
  private String name;

  @Column(name = "description", length = 255, nullable = false)
  private String description;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "is_active", nullable = false)
  private Boolean isActive = true;

  @Column(name = "address", length = 255, unique = true, nullable = false)
  private String address;

  @Column(name = "event_image", nullable = false)
  private Boolean eventImage = true;

  @Column(name = "aibox_installed_at")
  private LocalDateTime aiboxInstalledAt;

  @Column(name = "open_beta_started_at")
  private LocalDateTime openBetaStartedAt;

  @Column(name = "released_at")
  private LocalDateTime releasedAt;

  @Column(name = "monitoring_started_at")
  private LocalDateTime monitoringStartedAt;

  @Column(name = "is_commissioning_mode", nullable = false)
  private Boolean isCommissioningMode = false;

  @Column(name = "is_demo_mode", nullable = false)
  private Boolean isDemoMode = false;

  @Column(name = "is_fire_alert_enabled", nullable = false)
  private Boolean isFireAlertEnabled = true;

  @Column(name = "is_deleted", nullable = false)
  private Boolean isDeleted = false;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  @Column(name = "zip_code", length = 5)
  private String zipCode;

  @Enumerated(EnumType.STRING)
  @Column(name = "customer_type", nullable = false)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private CustomerType customerType = CustomerType.GENERAL;

  public Client() {
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }

  public Client(String name, String description) {
    this.name = name;
    this.description = description;
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }

  public Client(UUID id, String name, String description) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.createdAt = LocalDateTime.now();
    this.updatedAt = LocalDateTime.now();
  }
}
