package com.alchera.indoor_fire.database.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.alchera.indoor_fire.database.types.Detection;

@Entity
@Getter
@Setter
@Table(name = "inference_log")
@ToString
public class InferenceLog {
  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  // camera entity 와 관계성을 두지 않은채로 관리, 이유로는 테스트 목적 or 데모 시연 과정에서
  // 관계성을 두지 않고도 InferenceLog를 생성할 수 있도록 하기 위함
  @Column(name = "camera_uuid")
  private String cameraUuid;

  @Column(name = "rtsp_url")
  private String rtspUrl;

  @Column(name = "capture_start_timestamp")
  private Long captureStartTimestamp;

  @Column(name = "capture_end_timestamp")
  private Long captureEndTimestamp;

  @Column(name = "queue_start_timestamp")
  private Long queueStartTimestamp;

  @Column(name = "queue_end_timestamp")
  private Long queueEndTimestamp;

  @Column(name = "consume_start_timestamp")
  private Long consumeStartTimestamp;

  @Column(name = "consume_end_timestamp")
  private Long consumeEndTimestamp;

  @Column(name = "inference_request_start_timestamp")
  private Long inferenceRequestStartTimestamp;

  @Column(name = "inference_request_end_timestamp")
  private Long inferenceRequestEndTimestamp;

  // 추론 로깅용 필드
  @Column(name = "detection_queue_task_id")
  private String detectionQueueTaskId;

  @Column(name = "detection_queue_start_timestamp")
  private Long detectionQueueStartTimestamp;

  @Column(name = "detection_queue_end_timestamp")
  private Long detectionQueueEndTimestamp;

  @Column(name = "fire_and_smoke_detection_start_timestamp")
  private Long fireAndSmokeDetectionStartTimestamp;

  @Column(name = "fire_and_smoke_detection_end_timestamp")
  private Long fireAndSmokeDetectionEndTimestamp;

  @Column(name = "anonymization_human_start_timestamp")
  private Long anonymizationHumanStartTimestamp;

  @Column(name = "anonymization_human_end_timestamp")
  private Long anonymizationHumanEndTimestamp;

  @Column(name = "anonymization_plate_start_timestamp")
  private Long anonymizationPlateStartTimestamp;

  @Column(name = "anonymization_plate_end_timestamp")
  private Long anonymizationPlateEndTimestamp;

  @Column(name = "anonymization_blur_start_timestamp")
  private Long anonymizationBlurStartTimestamp;

  @Column(name = "anonymization_blur_end_timestamp")
  private Long anonymizationBlurEndTimestamp;

  @Column(name = "event_request_start_timestamp")
  private Long eventRequestStartTimestamp;

  // AIBox Confidence 값
  @Column(name = "fire_confidence_ai_box")
  private Float fireConfidenceAiBox;

  @Column(name = "smoke_confidence_ai_box")
  private Float smokeConfidenceAiBox;

  @Column(name = "person_confidence_ai_box")
  private Float personConfidenceAiBox;

  @Column(name = "plate_confidence_ai_box")
  private Float plateConfidenceAiBox;

  // VLM 관련 필드
  @Column(name = "fire_confidence_vlm")
  private Double confidenceVlm;

  @Column(name = "description_vlm")
  private String descriptionVlm;

  @Column(name = "event_id")
  private String eventId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "fire_detections_ai_box", columnDefinition = "jsonb")
  private List<Detection> fireDetectionsAiBox;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "smoke_detections_ai_box", columnDefinition = "jsonb")
  private List<Detection> smokeDetectionsAiBox;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "person_detections_ai_box", columnDefinition = "jsonb")
  private List<Detection> personDetectionsAiBox;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "plate_detections_ai_box", columnDefinition = "jsonb")
  private List<Detection> plateDetectionsAiBox;

  @Column(name = "process_time_vlm")
  private Double processTimeVlm;

  @Column(name = "event_request_end_timestamp")
  private Long eventRequestEndTimestamp;

  @Column(name = "fire_detected", columnDefinition = "boolean")
  private Boolean fireDetected;

  @Column(name = "alarm_threshold")
  private Double alarmThreshold;

  @Column(name = "detection_api_service_version")
  private String detectionApiServiceVersion;

  @Column(name = "is_commissioning_mode", nullable = false)
  private Boolean isCommissioningMode = false;

  @Column(name = "passed_hitl", nullable = false)
  private Boolean passedHitl = false;

  @Column(name = "hitl_id")
  private String hitlId;
}
