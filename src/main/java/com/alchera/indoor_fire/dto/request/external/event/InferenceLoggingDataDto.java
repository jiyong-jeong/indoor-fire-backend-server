package com.alchera.indoor_fire.dto.request.external.event;

import java.util.ArrayList;
import java.util.List;

import com.alchera.indoor_fire.database.types.Detection;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class InferenceLoggingDataDto {

  private String detectionQueueTaskId;
  private Long detectionQueueStartTimestamp;
  private Long detectionQueueEndTimestamp;
  private Long fireAndSmokeDetectionStartTimestamp;
  private Long fireAndSmokeDetectionEndTimestamp;
  private Long anonymizationHumanStartTimestamp;
  private Long anonymizationHumanEndTimestamp;
  private Long anonymizationPlateStartTimestamp;
  private Long anonymizationPlateEndTimestamp;
  private Long anonymizationBlurStartTimestamp;
  private Long anonymizationBlurEndTimestamp;
  private Long eventRequestStartTimestamp;
  private Float fireConfidenceAiBox;
  private Float smokeConfidenceAiBox;
  private Float personConfidenceAiBox;
  private Float plateConfidenceAiBox;

  // 부모 클래스의 필드들도 추가해야 함 (ImageDataObject에서 상속한 필드들)
  private String id;
  private String cameraUuid;
  private String rtspUrl;
  private Long captureStartTimestamp;
  private Long captureEndTimestamp;
  private Long queueStartTimestamp;
  private Long queueEndTimestamp;
  private Long consumeStartTimestamp;
  private Long consumeEndTimestamp;
  private Long inferenceRequestStartTimestamp;
  private Long inferenceRequestEndTimestamp;
  private Integer referenceCount;
  private Boolean released;

  // 새로 추가되는 detection 필드들
  private List<Detection> fireDetections = new ArrayList<>();
  private List<Detection> smokeDetections = new ArrayList<>();
  private List<Detection> personDetections = new ArrayList<>();
  private List<Detection> plateDetections = new ArrayList<>();
}