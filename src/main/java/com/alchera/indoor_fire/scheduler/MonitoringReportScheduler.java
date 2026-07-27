package com.alchera.indoor_fire.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.monitoring.MonitoringSlackNotificationService;

/**
 * 모니터링 리포트 스케줄러
 * 매일 오전 7시에 전날의 모니터링 데이터를 분석하여 Slack으로 알림 전송
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class MonitoringReportScheduler {

    private final MonitoringSlackNotificationService monitoringSlackNotificationService;
    
    /**
     * 매일 오전 7시에 실행
     * cron = "초 분 시 일 월 요일"
     */
    @Scheduled(cron = "${scheduler.monitoring-report.cron:0 0 7 * * ?}")
    public void sendDailyMonitoringReport() {
        log.info("Starting scheduled monitoring report at 7:00 AM");
        try {
            monitoringSlackNotificationService.sendDailyMonitoringReport();
            log.info("Successfully completed daily monitoring report");
        } catch (Exception e) {
            log.error("Failed to execute scheduled monitoring report", e);
        }
    }
    
    /**
     * 테스트용 - 10분마다 실행 (필요시 주석 해제)
     * 운영 환경에서는 비활성화 필요
     */
    // @Scheduled(fixedDelay = 600000) // 10분
    public void testMonitoringReport() {
        log.info("Running test monitoring report");
        try {
            monitoringSlackNotificationService.sendDailyMonitoringReport();
        } catch (Exception e) {
            log.error("Failed to execute test monitoring report", e);
        }
    }
}