package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "api_histories")
public class ApiHistories {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @JoinColumn(name = "client_id", nullable = true)
  private UUID clientId;

  @JoinColumn(name = "device_id", nullable = true)
  private UUID deviceId;

  @Column(name = "api_name", nullable = true)
  private String apiName;

  @Column(name = "start_time", nullable = true)
  private LocalDateTime startTime;

  @Column(name = "end_time", nullable = true)
  private LocalDateTime endTime;

  @Column(name = "status", nullable = true)
  private String status;

  @Column(name = "client_ip", nullable = true)
  private String clientIp;

  @Column(name = "method", nullable = true)
  private String method;

  @Column(name = "error_message", nullable = true, length = 1000)
  private String errorMessage;
}
