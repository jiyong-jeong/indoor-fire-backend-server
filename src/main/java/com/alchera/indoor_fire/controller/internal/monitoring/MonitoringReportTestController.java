package com.alchera.indoor_fire.controller.internal.monitoring;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * 모니터링 Slack 테스트 컨트롤러
 */
@RestController
@RequestMapping("/admin/monitoring/slack")
@Slf4j
@RequiredArgsConstructor
public class MonitoringReportTestController {

    @Value("${slack.webhook.monitoring.url:}")
    private String monitoringWebhookUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Slack 연결 테스트 - 간단한 메시지 전송
     * POST /admin/monitoring/slack/test
     */
    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> testSlackConnection() {
        log.info("Testing Slack connection");
        
        try {
            if (monitoringWebhookUrl == null || monitoringWebhookUrl.isEmpty()) {
                Map<String, Object> error = new HashMap<>();
                error.put("error", "Slack webhook URL is not configured");
                error.put("status", "error");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
            }
            
            // 테스트 메시지 생성
            String testMessage = "🧪 *모니터링 Slack 연동 테스트*\n" +
                                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                                "✅ Slack 연결이 정상적으로 작동합니다.\n" +
                                "채널: #파이어스카우트-실내화재-monitoring-service\n" +
                                "시간: " + java.time.LocalDateTime.now();
            
            // Slack으로 전송
            Map<String, Object> payload = new HashMap<>();
            payload.put("text", testMessage);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            restTemplate.postForEntity(monitoringWebhookUrl, request, String.class);
            
            Map<String, Object> result = new HashMap<>();
            result.put("message", "Slack 테스트 메시지가 성공적으로 전송되었습니다.");
            result.put("webhook_configured", true);
            result.put("status", "success");
            
            log.info("Successfully sent test message to Slack");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            log.error("Failed to send test message to Slack", e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("webhook_url", monitoringWebhookUrl != null ? "configured" : "not configured");
            error.put("status", "error");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 샘플 모니터링 알림 전송 (임계값 체크 없이 강제 전송)
     * POST /admin/monitoring/slack/sample
     */
    @PostMapping("/sample")
    public ResponseEntity<Map<String, Object>> sendSampleAlert() {
        log.info("Sending sample monitoring alert");
        
        try {
            if (monitoringWebhookUrl == null || monitoringWebhookUrl.isEmpty()) {
                Map<String, Object> error = new HashMap<>();
                error.put("error", "Slack webhook URL is not configured");
                error.put("status", "error");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
            }
            
            // 샘플 알림 메시지 생성
            String sampleMessage = "🔍 *일일 모니터링 리포트 (샘플)*\n" +
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n" +
                "📅 분석 날짜: 2024-02-09\n" +
                "🚨 알림 현황: HIGH(1건), MEDIUM(2건)\n\n" +
                "🔴 *HIGH 심각도*\n" +
                "• *프레임 캡쳐 성공률 급감*\n" +
                "  디바이스: TEST_DEVICE_01\n" +
                "  현재값: 65.5% (전일: 95.2%)\n" +
                "  임계값: 75% 미만\n\n" +
                "🟡 *MEDIUM 심각도*\n" +
                "• *YOLO 화재 감지 시간 급증*\n" +
                "  디바이스: TEST_DEVICE_02\n" +
                "  현재값: 1.35초 (전일: 0.45초)\n" +
                "  임계값: 1초 이상\n\n" +
                "• *프레임 캡쳐 처리 시간 급증*\n" +
                "  디바이스: TEST_DEVICE_03\n" +
                "  현재값: 2.15초 (전일: 0.95초)\n" +
                "  임계값: 2초 이상\n\n" +
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                "⚠️ 이것은 테스트 메시지입니다!";
            
            // Slack으로 전송
            Map<String, Object> payload = new HashMap<>();
            payload.put("text", sampleMessage);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            restTemplate.postForEntity(monitoringWebhookUrl, request, String.class);
            
            Map<String, Object> result = new HashMap<>();
            result.put("message", "샘플 모니터링 알림이 성공적으로 전송되었습니다.");
            result.put("type", "sample_alert");
            result.put("status", "success");
            
            log.info("Successfully sent sample alert to Slack");
            return ResponseEntity.ok(result);
            
        } catch (Exception e) {
            log.error("Failed to send sample alert to Slack", e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("status", "error");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * Webhook URL 확인
     * GET /admin/monitoring/slack/config
     */
    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> checkWebhookConfig() {
        Map<String, Object> result = new HashMap<>();
        result.put("webhook_configured", monitoringWebhookUrl != null && !monitoringWebhookUrl.isEmpty());
        result.put("webhook_url_masked", monitoringWebhookUrl != null && !monitoringWebhookUrl.isEmpty() 
            ? monitoringWebhookUrl.substring(0, 30) + "..." : "not configured");
        result.put("channel", "#파이어스카우트-실내화재-monitoring-service");
        result.put("status", "success");
        
        return ResponseEntity.ok(result);
    }
}