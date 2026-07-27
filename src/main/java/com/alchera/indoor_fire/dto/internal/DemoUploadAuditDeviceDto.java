package com.alchera.indoor_fire.dto.internal;

import lombok.Builder;
import lombok.Getter;

/**
 * 실시간 업로드 옵션 일일 감사(FSIF-1453) 알림에 표기할 device 요약.
 *
 * 시연용 옵션(is_captured_image_upload)이 켜진 채 방치된 device 를 CS 가 식별하고
 * Backoffice 옵션 관리에서 직접 OFF 할 수 있도록 name/description 중심으로 구성한다.
 */
@Getter
@Builder
public class DemoUploadAuditDeviceDto {
  private final String deviceName;
  private final String deviceDescription;
  private final String clientName;
  private final Integer imageCaptureInterval;
}
