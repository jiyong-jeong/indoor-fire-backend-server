package com.alchera.indoor_fire.service.device;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.dto.internal.DemoUploadAuditDeviceDto;
import com.alchera.indoor_fire.service.slack.SlackService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 실시간 업로드 옵션(is_captured_image_upload) 일일 감사(FSIF-1453).
 *
 * 시연 옵션이 켜진 채 방치된 device 를 매일 집계해 CS 실무자에게 Slack 으로 알린다.
 * 6/23 근본 원인(시연 옵션 ON 방치)의 재발을 24시간 내 발각하기 위한 조치.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemoUploadAuditService {

  private final DeviceRepository deviceRepository;
  private final SlackService slackService;

  /**
   * 삭제되지 않은 전체 device 중 업로드 옵션이 켜진 목록을 집계해 Slack 알림을 발송한다.
   * 0대여도 '이상 없음' 리포트를 발송한다(발송 정책 — 담당자 답변 7).
   */
  @Transactional(readOnly = true)
  public void runDailyAudit() {
    List<Device> devices = deviceRepository.findByIsCapturedImageUploadIsTrueAndIsDeletedIsFalseOrderByCreatedAtAsc();

    List<DemoUploadAuditDeviceDto> items = devices.stream()
        .map(d -> DemoUploadAuditDeviceDto.builder()
            .deviceName(d.getName())
            .deviceDescription(d.getDescription())
            .clientName(d.getClient() != null ? d.getClient().getName() : null)
            .imageCaptureInterval(d.getImageCaptureInterval())
            .build())
        .collect(Collectors.toList());

    log.info("Demo upload audit: {} device(s) with captured-image-upload ON", items.size());
    slackService.sendDemoUploadAuditAlert(items);
  }
}
