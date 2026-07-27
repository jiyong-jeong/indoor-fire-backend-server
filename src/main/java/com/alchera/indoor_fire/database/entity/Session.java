package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import com.alchera.indoor_fire.database.types.PlatformType;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Entity
@Getter
@Setter
@Table(name = "session", uniqueConstraints = { @UniqueConstraint(columnNames = { "user_id", "platform_type" }) })
@ToString
public class Session {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @Column(name = "jwt_token", nullable = false)
  private String jwtToken;

  @Column(name = "platform_type", nullable = false)
  @Enumerated
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private PlatformType platformType;

  @Column(name = "user_agent", nullable = true)
  private String userAgent;

  @Column(name = "custom_header", nullable = true)
  private String customHeader;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "expired_at", nullable = false)
  private LocalDateTime expiredAt;
}
