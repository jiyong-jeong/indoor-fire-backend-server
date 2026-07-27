package com.alchera.indoor_fire.controller.internal.monitoring;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.alchera.indoor_fire.service.monitoring.MonitoringSlackNotificationService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 모니터링 리포트 테스트용 API 컨트롤러
 */
@RestController
@RequestMapping("/admin/monitoring/report")
@Slf4j
@RequiredArgsConstructor
public class MonitoringReportController {

    private final MonitoringSlackNotificationService monitoringSlackNotificationService;

    /**
     * 모니터링 리포트 수동 실행 (어제 데이터 기준)
     * POST /admin/monitoring/report/trigger
     */
    @PostMapping("/trigger")
    public ResponseEntity<Map<String, Object>> triggerMonitoringReport() {
        log.info("Manual monitoring report trigger requested");
        
        try {
            // 어제 날짜 기준으로 리포트 실행
            monitoringSlackNotificationService.sendDailyMonitoringReport();
            
            Map<String, Object> result = new HashMap<>();
            result.put("message", "모니터링 리포트가 성공적으로 전송되었습니다.");
            result.put("targetDate", LocalDate.now().minusDays(1).toString());
            result.put("timestamp", System.currentTimeMillis());
            result.put("status", "success");
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Failed to trigger monitoring report: {}", e.getMessage(), e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("errorType", e.getClass().getSimpleName());
            error.put("timestamp", System.currentTimeMillis());
            error.put("status", "error");
            
            // 스택트레이스 첫 5줄 추가
            if (e.getStackTrace() != null && e.getStackTrace().length > 0) {
                List<String> stackTrace = new ArrayList<>();
                for (int i = 0; i < Math.min(5, e.getStackTrace().length); i++) {
                    stackTrace.add(e.getStackTrace()[i].toString());
                }
                error.put("stackTrace", stackTrace);
            }
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 특정 날짜의 모니터링 리포트 실행
     * POST /admin/monitoring/report/trigger-by-date?date=2024-02-09
     * 
     * @param date 분석할 날짜 (해당 날짜와 그 전날 데이터를 비교)
     */
    @PostMapping("/trigger-by-date")
    public ResponseEntity<Map<String, Object>> triggerMonitoringReportByDate(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        
        log.info("Manual monitoring report trigger requested for date: {}", date);
        
        try {
            // 특정 날짜 기준으로 리포트 실행
            monitoringSlackNotificationService.sendDailyMonitoringReport(date);
            
            Map<String, Object> result = new HashMap<>();
            result.put("message", "모니터링 리포트가 성공적으로 전송되었습니다.");
            result.put("targetDate", date.toString());
            result.put("compareDate", date.minusDays(1).toString());
            result.put("timestamp", System.currentTimeMillis());
            result.put("status", "success");
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Failed to trigger monitoring report for date: {}", date, e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("requestedDate", date.toString());
            error.put("timestamp", System.currentTimeMillis());
            error.put("status", "error");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 모니터링 리포트 테스트 (Slack 전송 없이 데이터만 확인)
     * GET /admin/monitoring/report/test
     */
    @GetMapping("/test")
    public ResponseEntity<Map<String, Object>> testMonitoringReport() {
        log.info("Monitoring report test requested");
        
        try {
            LocalDate yesterday = LocalDate.now().minusDays(1);
            
            Map<String, Object> result = new HashMap<>();
            result.put("message", "테스트 정보");
            result.put("targetDate", yesterday.toString());
            result.put("compareDate", yesterday.minusDays(1).toString());
            result.put("scheduledTime", "매일 오전 7시");
            result.put("slackChannel", "#파이어스카우트-실내화재-monitoring-service");
            result.put("thresholds", Map.of(
                "frameCaptureSuccessRate", "75% 미만 = HIGH",
                "processingTime", "2초 이상 = MEDIUM",
                "fireDetectionTime", "1초 이상 = MEDIUM",
                "anonymizationTime", "1초 이상 = MEDIUM"
            ));
            result.put("timestamp", System.currentTimeMillis());
            result.put("status", "success");
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Failed to get monitoring report test info", e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("timestamp", System.currentTimeMillis());
            error.put("status", "error");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
}