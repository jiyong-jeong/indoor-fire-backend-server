package com.alchera.indoor_fire.scheduler;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.database.types.ReportTriggerType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 매주 금요일 오후 1시(KST) 전체 활성 고객사 주간 리포트 자동 발송 트리거.
 *
 * 대상 기간은 발송일 기준 직전 7일(지난 금 ~ 목). 켜고 끄기는
 * scheduler.weekly-report.enabled 로 제어하며, 노드별 env override 가능하다.
 * WeeklyReportScheduler 는 컨트롤러가 함께 주입하는 서비스라 트리거만 별도 분리했다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.weekly-report.enabled", havingValue = "true", matchIfMissing = false)
public class WeeklyReportCronScheduler {

  static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

  private final WeeklyReportScheduler weeklyReportScheduler;

  @Scheduled(cron = "${scheduler.weekly-report.cron:0 0 13 ? * FRI}", zone = "Asia/Seoul")
  public void sendWeeklyReports() {
    LocalDate runDate = LocalDate.now(ZONE);
    LocalDate startDate = startDateFor(runDate);
    LocalDate endDate = endDateFor(runDate);

    log.info("Starting scheduled weekly report dispatch: period={} ~ {}", startDate, endDate);
    try {
      weeklyReportScheduler.sendReports(startDate, endDate, ReportTriggerType.SCHEDULED);
      log.info("Scheduled weekly report dispatch completed: period={} ~ {}", startDate, endDate);
    } catch (Exception e) {
      log.error("Error during scheduled weekly report dispatch: {}", e.getMessage(), e);
    }
  }

  /** 발송일 기준 직전 7일의 시작일(지난 금요일). */
  static LocalDate startDateFor(LocalDate runDate) {
    return runDate.minusDays(7);
  }

  /** 발송일 기준 직전 7일의 종료일(어제 목요일). */
  static LocalDate endDateFor(LocalDate runDate) {
    return runDate.minusDays(1);
  }
}
