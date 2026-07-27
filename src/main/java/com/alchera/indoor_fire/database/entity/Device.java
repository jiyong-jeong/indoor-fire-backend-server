package com.alchera.indoor_fire.database.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import com.alchera.indoor_fire.database.converter.PasswordCryptoConverter;
import com.alchera.indoor_fire.database.types.ConnectionStatus;

@Entity
@Getter
@Setter
@Table(name = "device", uniqueConstraints = {
    @UniqueConstraint(columnNames = { "name", "client_id" })
})
public class Device {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne
  @JoinColumn(name = "client_id", nullable = true)
  private Client client;

  @Column(name = "name", nullable = false, unique = true)
  private String name;

  @Column(name = "description", length = 255)
  private String description;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "is_active", nullable = false)
  private Boolean isActive;

  @Column(name = "is_vlm_bypass", nullable = false)
  private Boolean isVlmBypass;

  @Column(name = "is_captured_image_upload", nullable = false)
  private Boolean isCapturedImageUpload;

  @Column(name = "is_inference_bypass", nullable = false)
  private Boolean isInferenceBypass;

  @Column(name = "is_anonymization_bypass", nullable = false)
  private Boolean isAnonymizationBypass;

  @Column(name = "fire_threshold", nullable = false)
  private Float fireThreshold;

  @Column(name = "smoke_threshold", nullable = false)
  private Float smokeThreshold;

  @Column(name = "person_threshold", nullable = false)
  private Float personThreshold;

  @Column(name = "plate_threshold", nullable = false)
  private Float plateThreshold;

  @Column(name = "access_ip", length = 255)
  private String accessIp;

  @Column(name = "access_name", length = 255)
  private String accessName;

  @Column(name = "access_password", length = 500)
  @Convert(converter = PasswordCryptoConverter.class)
  private String accessPassword;

  @Column(name = "device_working_directory_path", length = 500)
  private String deviceWorkingDirectoryPath;

  @Column(name = "ai_box_version", length = 100)
  private String aiBoxVersion;

  @Column(name = "ai_box_updated_at")
  private LocalDateTime aiBoxUpdatedAt;

  @Column(name = "detection_api_service_version", length = 100)
  private String detectionApiServiceVersion;

  @Column(name = "detection_api_service_updated_at")
  private LocalDateTime detectionApiServiceUpdatedAt;

  @Column(name = "image_capture_interval", nullable = false)
  private Integer imageCaptureInterval;

  @Column(name = "prometheus_job", length = 255, unique = true)
  private String prometheusJob;

  @Column(name = "pre_demo_is_vlm_bypass")
  private Boolean preDemoIsVlmBypass;

  @Column(name = "pre_demo_is_inference_bypass")
  private Boolean preDemoIsInferenceBypass;

  @Column(name = "pre_demo_is_anonymization_bypass")
  private Boolean preDemoIsAnonymizationBypass;

  @Column(name = "pre_demo_is_captured_image_upload")
  private Boolean preDemoIsCapturedImageUpload;

  @Column(name = "pre_demo_image_capture_interval")
  private Integer preDemoImageCaptureInterval;

  @Column(name = "is_deleted", nullable = false)
  private Boolean isDeleted = false;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "connection_status", nullable = false, columnDefinition = "connection_status")
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.NAMED_ENUM)
  private ConnectionStatus connectionStatus = ConnectionStatus.UNKNOWN;

  // AI Box 가 POST /devices/config 를 마지막으로 보낸 시각.
  // DeviceHeartbeatService 가 이 값을 기준으로 timeout 초과 device 를 FAILED 로 전이시킨다.
  @Column(name = "last_config_at")
  private LocalDateTime lastConfigAt;

  /**
   * Prometheus 지표 조회가 가능한 device 인지 — 빈 문자열('')은 null 과 동일하게 미설정으로 본다.
   *
   * DB 에 ''로 들어온 device 를 null 체크만 하는 곳에서 통과시키면 지표가 전부 null 인 HwUnit 이 만들어져
   * 주간 리포트 노티에서 '데이터 미수집'과 '판정 제외'로 중복 집계된다(FSIF-1460).
   * prometheusJob 을 소비하는 모든 지점은 이 판정을 사용한다.
   */
  public boolean hasPrometheusJob() {
    return prometheusJob != null && !prometheusJob.isBlank();
  }
}
