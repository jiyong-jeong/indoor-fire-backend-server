package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import com.alchera.indoor_fire.database.types.UserRole;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "users", uniqueConstraints = {
    @UniqueConstraint(columnNames = { "login_id" })
})
public class User {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "client_id", nullable = true)
  private Client client;

  @Column(name = "name")
  private String name;

  @Column(name = "description", length = 255)
  private String description;

  @Column(name = "email", length = 255)
  private String email;

  @Column(name = "phone", length = 255)
  private String phone;

  @Column(name = "role", nullable = false)
  @Enumerated
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private UserRole role;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "login_id", nullable = false)
  private String loginId;

  @Column(name = "password", nullable = false)
  private String password;

  @Column(name = "salt", nullable = false)
  private String salt;

  @Column(name = "is_active", nullable = false)
  private boolean isActive;

  @Column(name = "temp_password", nullable = true)
  private String tempPassword;

  @Column(name = "is_deleted", nullable = false)
  private Boolean isDeleted = false;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  public User() {
  }

  public User(
      Client client,
      String name,
      String description,
      String email,
      String phone,
      UserRole role,
      String loginId,
      String password,
      String salt,
      boolean isActive) {
    this.client = client;
    this.name = name;
    this.description = description;
    this.email = email;
    this.phone = phone;
    this.role = role;
    this.loginId = loginId;
    this.password = password;
    this.salt = salt;
    this.isActive = isActive;
  }
}
