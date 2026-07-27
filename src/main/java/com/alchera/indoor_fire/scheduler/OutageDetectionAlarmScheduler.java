package com.alchera.indoor_fire.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.alarm.OutageDetectionAlarmService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 장애 탐지 알람 폴링 스케줄러 (FSIF-1456).
 *
 * scheduler.outage-alarm.enabled=true 인 노드에서만 활성화된다. 다중 노드에서 동시에 켜면
 * 동일 알람이 중복 발송되므로(집계 쿼리는 전 노드 기준) 단일 노드에서만 켜는 것을 권장한다.
 * 상세는 docs/outage-detection-alarms.md.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.outage-alarm.enabled", havingValue = "true", matchIfMissing = false)
public class OutageDetectionAlarmScheduler {

  private final OutageDetectionAlarmService outageDetectionAlarmService;

  @Scheduled(cron = "${scheduler.outage-alarm.cron:0 * * * * ?}")
  public void pollOutageAlarms() {
    try {
      outageDetectionAlarmService.evaluateAll();
    } catch (Exception e) {
      log.error("장애 탐지 알람 평가 실패: {}", e.getMessage(), e);
    }
  }
}
