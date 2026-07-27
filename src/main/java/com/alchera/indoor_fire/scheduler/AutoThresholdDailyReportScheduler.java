package com.alchera.indoor_fire.scheduler;

import java.time.LocalDate;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.threshold.AutoThresholdDailyReportService;
import com.alchera.indoor_fire.util.time.KstTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 일일 상승 요약 트리거(FSIF-1478 후속).
 *
 * 매일 09:00 KST 에 '전일(KST)' 상승분을 집계해 Slack 요약을 발송한다.
 * scheduler.auto-threshold-daily-report.enabled 로 on/off, cron 은 프로퍼티로 override 가능하다.
 * ⚠️ 다중 노드 중복 발송 방지 = enabled 를 1개 노드에서만 true 로 둔다(별도 DB 락 없음).
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.auto-threshold-daily-report.enabled", havingValue = "true", matchIfMissing = false)
public class AutoThresholdDailyReportScheduler {

  private final AutoThresholdDailyReportService autoThresholdDailyReportService;

  @Scheduled(cron = "${scheduler.auto-threshold-daily-report.cron:0 0 9 * * ?}", zone = "Asia/Seoul")
  public void runDailySummary() {
    LocalDate yesterday = LocalDate.now(KstTime.KST).minusDays(1);
    log.info("Starting scheduled auto threshold summary for {}", yesterday);
    try {
      autoThresholdDailyReportService.sendDailySummary(yesterday);
      log.info("Scheduled auto threshold summary completed for {}", yesterday);
    } catch (Exception e) {
      log.error("Error during auto threshold summary: {}", e.getMessage(), e);
    }
  }
}
