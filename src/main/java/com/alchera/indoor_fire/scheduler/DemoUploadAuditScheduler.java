package com.alchera.indoor_fire.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.device.DemoUploadAuditService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 실시간 업로드 옵션 일일 감사 트리거(FSIF-1453).
 *
 * 매일 09:00 KST 에 시연용 업로드 옵션이 켜진 device 를 집계해 Slack 알림을 발송한다.
 * scheduler.demo-upload-audit.enabled 로 on/off, cron 은 프로퍼티로 override 가능하다.
 * QA·Prod 양쪽에서 돌리며 알림에 환경 라벨(QA/PROD)로 구분한다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.demo-upload-audit.enabled", havingValue = "true", matchIfMissing = false)
public class DemoUploadAuditScheduler {

  private final DemoUploadAuditService demoUploadAuditService;

  @Scheduled(cron = "${scheduler.demo-upload-audit.cron:0 0 9 * * ?}", zone = "Asia/Seoul")
  public void runDailyAudit() {
    log.info("Starting scheduled demo upload option audit");
    try {
      demoUploadAuditService.runDailyAudit();
      log.info("Scheduled demo upload option audit completed");
    } catch (Exception e) {
      log.error("Error during demo upload option audit: {}", e.getMessage(), e);
    }
  }
}
