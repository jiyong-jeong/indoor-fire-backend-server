package com.alchera.indoor_fire.database.types;

/**
 * Auto Threshold 이력의 변경 출처 (FSIF-1478).
 * AUTO   : 이벤트 발생에 따른 자동 조정 (EventCreationService.adjustThresholdIfEnabled)
 * MANUAL : 관리자 화면에서의 수동 변경 (CameraService.updateCamera)
 */
public enum ThresholdChangeSource {
  AUTO,
  MANUAL
}
