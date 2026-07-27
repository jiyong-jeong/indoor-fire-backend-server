package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.hibernate.type.SqlTypes;

import com.alchera.indoor_fire.database.types.DeviceType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/*
 * 
-- user_tokens 테이블을 생성합니다
CREATE TABLE user_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL,
  token VARCHAR(255) NOT NULL,
  device_type device_type NOT NULL,
  device_info JSONB,
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),
  last_used_at TIMESTAMP,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,

  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE (token)
);

-- 인덱스 생성
CREATE INDEX idx_user_tokens_user_id ON user_tokens(user_id);
CREATE INDEX idx_user_tokens_token ON user_tokens(token);
CREATE INDEX idx_user_tokens_device_type ON user_tokens(device_type);

 */
@Entity
@Table(name = "user_firebase_tokens")
@Getter
@Setter
public class UserFirebaseTokens {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "user_id", nullable = true)
  private User user;

  @Column(name = "token", nullable = false)
  private String token;

  @Column(name = "device_type", nullable = false)
  @Enumerated
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private DeviceType deviceType;

  @Column(name = "device_info", nullable = true)
  @JdbcTypeCode(SqlTypes.JSON)
  private String deviceInfo;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "last_used_at", nullable = true)
  private LocalDateTime lastUsedAt;

  @Column(name = "is_active", nullable = false)
  private Boolean isActive;

}
