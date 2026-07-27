package com.alchera.indoor_fire.service.monitoring;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.database.repository.DeviceMonitoringRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class MonitoringSlackNotificationService {

    @Value("${slack.webhook.monitoring.url:}")
    private String monitoringWebhookUrl;

    private final DeviceMonitoringRepository deviceMonitoringRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    
    // 임계값 상수
    private static final double CAPTURE_SUCCESS_RATE_THRESHOLD = 75.0; // 75% 미만 HIGH
    private static final double PROCESSING_TIME_THRESHOLD = 2000.0;   // 2초 이상 MEDIUM
    private static final double FIRE_DETECTION_TIME_THRESHOLD = 1000.0; // 1초 이상 MEDIUM
    private static final double ANONYMIZATION_TIME_THRESHOLD = 1000.0;  // 1초 이상 MEDIUM
    
    /**
     * 매일 오전 7시에 실행될 모니터링 리포트
     */
    public void sendDailyMonitoringReport() {
        sendDailyMonitoringReport(LocalDate.now().minusDays(1));
    }
    
    /**
     * 특정 날짜 기준 모니터링 리포트
     * @param targetDate 분석할 날짜 (이 날짜와 전날 데이터를 비교)
     */
    public void sendDailyMonitoringReport(LocalDate targetDate) {
        log.info("====== Starting daily monitoring report generation ======");
        log.info("Target date: {}", targetDate);
        
        try {
            // 대상 날짜 데이터 조회
            LocalDateTime targetStart = targetDate.atStartOfDay();
            LocalDateTime targetEnd = targetDate.atTime(LocalTime.MAX);
            log.info("Querying data between {} and {}", targetStart, targetEnd);
            
            List<DeviceMonitoring> targetData = deviceMonitoringRepository
                .findByCreatedAtBetween(targetStart, targetEnd);
            
            log.info("Found {} monitoring records for {}", targetData.size(), targetDate);
            
            // 디바이스별로 데이터 확인
            log.info("Processing device data...");
            Map<String, Long> deviceCounts = new HashMap<>();
            for (DeviceMonitoring monitoring : targetData) {
                if (monitoring.getDevice() != null) {
                    String deviceInfo = monitoring.getDevice().getId() + " (" + 
                                      (monitoring.getDevice().getName() != null ? monitoring.getDevice().getName() : "NO_NAME") + ")";
                    deviceCounts.merge(deviceInfo, 1L, Long::sum);
                } else {
                    log.warn("Found monitoring record with null device: {}", monitoring.getId());
                }
            }
            log.info("Data by device: {}", deviceCounts);
            
            if (targetData.isEmpty()) {
                log.warn("No monitoring data found for {}. Sending no-data notification.", targetDate);
                String noDataMessage = formatNoDataMessage(targetDate);
                sendToSlack(noDataMessage);
                return;
            }
            
            // 비교할 전날 데이터 조회
            LocalDate compareDate = targetDate.minusDays(1);
            LocalDateTime compareStart = compareDate.atStartOfDay();
            LocalDateTime compareEnd = compareDate.atTime(LocalTime.MAX);
            log.info("Querying compare data between {} and {}", compareStart, compareEnd);
            
            List<DeviceMonitoring> compareData = deviceMonitoringRepository
                .findByCreatedAtBetween(compareStart, compareEnd);
            
            log.info("Found {} compare records for {}", compareData.size(), compareDate);
            
            // 알림 생성
            List<AlertInfo> alerts = analyzeMetrics(targetData, compareData);
            
            log.info("Generated {} alerts after analysis", alerts.size());
            
            // 디바이스 수 계산
            int uniqueDeviceCount = (int) targetData.stream()
                .map(m -> m.getDevice())
                .filter(Objects::nonNull)
                .map(d -> d.getId())
                .distinct()
                .count();
            
            // 알림 여부와 관계없이 Slack 메시지 전송
            String message;
            if (alerts.isEmpty()) {
                log.info("No threshold violations found. Sending normal status report.");
                message = formatNormalStatusMessage(targetDate, targetData.size(), uniqueDeviceCount, targetData);
            } else {
                message = formatSlackMessage(targetDate, alerts, targetData.size(), targetData);
            }
            sendToSlack(message);
            
        } catch (Exception e) {
            log.error("====== MONITORING REPORT FAILED ======");
            log.error("Target date: {}", targetDate);
            log.error("Error type: {}", e.getClass().getName());
            log.error("Error message: {}", e.getMessage());
            log.error("Stack trace:", e);
            throw new RuntimeException("Failed to generate monitoring report: " + e.getMessage(), e);
        }
    }
    
    /**
     * 메트릭 분석 및 알림 생성
     */
    private List<AlertInfo> analyzeMetrics(List<DeviceMonitoring> currentData, List<DeviceMonitoring> previousData) {
        List<AlertInfo> alerts = new ArrayList<>();
        
        log.info("======== ANALYZING METRICS ========");
        log.info("Current data size: {}, Previous data size: {}", 
                currentData.size(), previousData.size());
        
        // 디바이스별로 그룹화 (Device가 null이 아닌 경우만)
        Map<UUID, List<DeviceMonitoring>> currentByDevice = currentData.stream()
            .filter(m -> m.getDevice() != null)
            .collect(Collectors.groupingBy(m -> m.getDevice().getId()));
        Map<UUID, List<DeviceMonitoring>> previousByDevice = previousData.stream()
            .filter(m -> m.getDevice() != null)
            .collect(Collectors.groupingBy(m -> m.getDevice().getId()));
        
        log.info("Grouped by {} devices in current, {} devices in previous", 
                currentByDevice.size(), previousByDevice.size());
        
        // 각 디바이스 ID 출력
        log.info("Current devices: {}", currentByDevice.keySet());
        log.info("Previous devices: {}", previousByDevice.keySet());
        
        for (Map.Entry<UUID, List<DeviceMonitoring>> entry : currentByDevice.entrySet()) {
            UUID deviceId = entry.getKey();
            List<DeviceMonitoring> deviceCurrentData = entry.getValue();
            List<DeviceMonitoring> devicePreviousData = previousByDevice.getOrDefault(deviceId, new ArrayList<>());
            
            String deviceIdStr = deviceId.toString();
            String deviceName = "Unknown Device";
            try {
                if (!deviceCurrentData.isEmpty() && deviceCurrentData.get(0).getDevice() != null) {
                    deviceName = deviceCurrentData.get(0).getDevice().getName();
                }
            } catch (Exception e) {
                log.warn("Could not get device name for device {}: {}", deviceIdStr, e.getMessage());
            }
            
            // 평균 계산
            double avgCaptureRate = calculateAverage(deviceCurrentData, DeviceMonitoring::getAvgFrameCaptureSuccessRate);
            double avgProcessingTime = calculateAverage(deviceCurrentData, DeviceMonitoring::getAvgProcessingTimeMs);
            double avgFireDetectionTime = calculateAverage(deviceCurrentData, DeviceMonitoring::getAvgFireDetectionTimeMs);
            double avgAnonymizationTime = calculateAverage(deviceCurrentData, DeviceMonitoring::getAvgAnonymizationTimeMs);
            
            // 중복 이미지 필터링 관련 합계 계산
            int totalDuplicateImages = deviceCurrentData.stream()
                .map(DeviceMonitoring::getTotalDuplicateImages)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            int totalFilteredBySize = deviceCurrentData.stream()
                .map(DeviceMonitoring::getTotalFilteredBySize)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            
            double prevCaptureRate = calculateAverage(devicePreviousData, DeviceMonitoring::getAvgFrameCaptureSuccessRate);
            double prevProcessingTime = calculateAverage(devicePreviousData, DeviceMonitoring::getAvgProcessingTimeMs);
            double prevFireDetectionTime = calculateAverage(devicePreviousData, DeviceMonitoring::getAvgFireDetectionTimeMs);
            double prevAnonymizationTime = calculateAverage(devicePreviousData, DeviceMonitoring::getAvgAnonymizationTimeMs);
            
            log.warn("Device {} ({}) metrics:", deviceIdStr, deviceName);
            log.warn("  - Capture Rate: current={} (threshold={}), previous={}", 
                    avgCaptureRate, CAPTURE_SUCCESS_RATE_THRESHOLD, prevCaptureRate);
            log.warn("  - Processing Time: current={} ms (threshold={}ms), previous={} ms", 
                    avgProcessingTime, PROCESSING_TIME_THRESHOLD, prevProcessingTime);
            log.warn("  - Fire Detection: current={} ms (threshold={}ms), previous={} ms", 
                    avgFireDetectionTime, FIRE_DETECTION_TIME_THRESHOLD, prevFireDetectionTime);
            log.warn("  - Anonymization: current={} ms (threshold={}ms), previous={} ms", 
                    avgAnonymizationTime, ANONYMIZATION_TIME_THRESHOLD, prevAnonymizationTime);
            
            // 1. 프레임 캡쳐 성공률 체크
            if (avgCaptureRate > 0 && avgCaptureRate < CAPTURE_SUCCESS_RATE_THRESHOLD) {
                log.warn("Adding HIGH alert: Capture rate {} < {}", avgCaptureRate, CAPTURE_SUCCESS_RATE_THRESHOLD);
                alerts.add(new AlertInfo(
                    deviceIdStr, 
                    "프레임 캡쳐 성공률 급감",
                    "High",
                    avgCaptureRate,
                    prevCaptureRate > 0 ? prevCaptureRate : 100.0,
                    "75% 미만",
                    "%"
                ));
            }
            
            // 2. 프레임 캡쳐 처리 시간 체크
            if (avgProcessingTime >= PROCESSING_TIME_THRESHOLD) {
                log.warn("Adding MEDIUM alert: Processing time {} >= {}", avgProcessingTime, PROCESSING_TIME_THRESHOLD);
                alerts.add(new AlertInfo(
                    deviceIdStr,
                    "프레임 캡쳐 처리 시간 급증",
                    "Medium",
                    avgProcessingTime / 1000.0, // ms to seconds
                    prevProcessingTime / 1000.0,
                    "2s 이상",
                    "초"
                ));
            }
            
            // 3. YOLO 화재 감지 시간 체크
            if (avgFireDetectionTime >= FIRE_DETECTION_TIME_THRESHOLD) {
                log.warn("Adding MEDIUM alert: Fire detection time {} >= {}", avgFireDetectionTime, FIRE_DETECTION_TIME_THRESHOLD);
                alerts.add(new AlertInfo(
                    deviceIdStr,
                    "YOLO 화재 감지 시간 급증",
                    "Medium",
                    avgFireDetectionTime / 1000.0,
                    prevFireDetectionTime / 1000.0,
                    "1s 이상",
                    "초"
                ));
            }
            
            // 4. YOLO 비식별화 시간 체크
            if (avgAnonymizationTime >= ANONYMIZATION_TIME_THRESHOLD) {
                log.warn("Adding MEDIUM alert: Anonymization time {} >= {}", avgAnonymizationTime, ANONYMIZATION_TIME_THRESHOLD);
                alerts.add(new AlertInfo(
                    deviceIdStr,
                    "YOLO 비식별화 시간 급증",
                    "Medium",
                    avgAnonymizationTime / 1000.0,
                    prevAnonymizationTime / 1000.0,
                    "1s 이상",
                    "초"
                ));
            }
        }
        
        return alerts;
    }
    
    /**
     * 평균값 계산 헬퍼 메소드
     */
    private double calculateAverage(List<DeviceMonitoring> data, 
                                   java.util.function.Function<DeviceMonitoring, Double> getter) {
        return data.stream()
            .map(getter)
            .filter(Objects::nonNull)
            .mapToDouble(Double::doubleValue)
            .average()
            .orElse(0.0);
    }
    
    /**
     * 데이터 없음 메시지 포맷팅
     */
    private String formatNoDataMessage(LocalDate reportDate) {
        StringBuilder message = new StringBuilder();
        
        message.append("📊 *일일 모니터링 리포트*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        
        message.append("📅 분석 날짜: ").append(reportDate.format(DATE_FORMATTER)).append("\n\n");
        
        message.append("⚠️ *모니터링 데이터 없음*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append("해당 날짜에 수집된 모니터링 데이터가 없습니다.\n\n");
        message.append("가능한 원인:\n");
        message.append("• 모든 디바이스가 오프라인 상태\n");
        message.append("• 모니터링 서비스 중단\n");
        message.append("• 데이터 수집 오류\n\n");
        
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append("⚠️ 시스템 상태를 확인해주세요.");
        
        return message.toString();
    }
    
    /**
     * 정상 상태 메시지 포맷팅
     */
    private String formatNormalStatusMessage(LocalDate reportDate, int totalRecords, int totalDevices, List<DeviceMonitoring> targetData) {
        StringBuilder message = new StringBuilder();
        
        // 헤더
        message.append("✅ *일일 모니터링 리포트 - 정상*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        
        // 요약
        message.append("📅 분석 날짜: ").append(reportDate.format(DATE_FORMATTER)).append("\n");
        message.append("📊 분석 대상: ").append(totalDevices).append("개 디바이스\n");
        message.append("📈 총 레코드: ").append(totalRecords).append("건\n\n");
        
        // 상태
        message.append("🟢 *모든 메트릭 정상 범위*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append("• 프레임 캡쳐 성공률: 75% 이상 ✓\n");
        message.append("• 프레임 처리 시간: 2초 미만 ✓\n");
        message.append("• YOLO 화재 감지 시간: 1초 미만 ✓\n");
        message.append("• YOLO 비식별화 시간: 1초 미만 ✓\n\n");
        
        // 디바이스별 필터링 통계
        message.append("📊 *디바이스별 필터링 통계*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        
        Map<UUID, List<DeviceMonitoring>> dataByDevice = targetData.stream()
            .filter(m -> m.getDevice() != null)
            .collect(Collectors.groupingBy(m -> m.getDevice().getId()));
        
        int grandTotalDuplicate = 0;
        int grandTotalFilteredBySize = 0;
        
        for (Map.Entry<UUID, List<DeviceMonitoring>> entry : dataByDevice.entrySet()) {
            UUID deviceId = entry.getKey();
            List<DeviceMonitoring> deviceData = entry.getValue();
            String deviceName = deviceData.get(0).getDevice().getName();
            String shortDeviceId = deviceId.toString().substring(0, 8);
            
            int deviceDuplicate = deviceData.stream()
                .map(DeviceMonitoring::getTotalDuplicateImages)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            int deviceFilteredBySize = deviceData.stream()
                .map(DeviceMonitoring::getTotalFilteredBySize)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            int deviceTotal = deviceDuplicate + deviceFilteredBySize;
            
            grandTotalDuplicate += deviceDuplicate;
            grandTotalFilteredBySize += deviceFilteredBySize;
            
            if (deviceTotal > 0) {
                message.append(String.format("📱 %s (ID: %s)\n", deviceName, shortDeviceId));
                message.append(String.format("  • 중복 이미지: %d건\n", deviceDuplicate));
                message.append(String.format("  • 크기 필터: %d건\n", deviceFilteredBySize));
                message.append(String.format("  • 소계: %d건\n\n", deviceTotal));
            }
        }
        
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append(String.format("📊 *전체 통계*\n"));
        message.append(String.format("• 총 중복 이미지: %d건\n", grandTotalDuplicate));
        message.append(String.format("• 총 크기 필터: %d건\n", grandTotalFilteredBySize));
        message.append(String.format("• 전체 필터링: %d건\n\n", grandTotalDuplicate + grandTotalFilteredBySize));
        
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append("시스템이 정상적으로 작동 중입니다.");
        
        return message.toString();
    }
    
    /**
     * Slack 메시지 포맷팅
     */
    private String formatSlackMessage(LocalDate reportDate, List<AlertInfo> alerts, int totalDevices, List<DeviceMonitoring> targetData) {
        StringBuilder message = new StringBuilder();
        
        // 헤더
        message.append("🔍 *파이어스카우트 일일 모니터링 리포트*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
        
        // 요약
        message.append("📅 분석 날짜: ").append(reportDate.format(DATE_FORMATTER)).append("\n");
        
        // 심각도별 그룹화
        Map<String, List<AlertInfo>> alertsBySeverity = alerts.stream()
            .collect(Collectors.groupingBy(a -> a.severity));
        
        long highCount = alertsBySeverity.getOrDefault("High", Collections.emptyList()).size();
        long mediumCount = alertsBySeverity.getOrDefault("Medium", Collections.emptyList()).size();
        
        message.append("🚨 알림 현황: HIGH(").append(highCount).append("건), MEDIUM(").append(mediumCount).append("건)\n\n");
        
        // HIGH 심각도 알림
        if (alertsBySeverity.containsKey("High")) {
            message.append("🔴 *HIGH 심각도*\n");
            for (AlertInfo alert : alertsBySeverity.get("High")) {
                formatAlert(message, alert);
            }
            message.append("\n");
        }
        
        // MEDIUM 심각도 알림
        if (alertsBySeverity.containsKey("Medium")) {
            message.append("🟡 *MEDIUM 심각도*\n");
            for (AlertInfo alert : alertsBySeverity.get("Medium")) {
                formatAlert(message, alert);
            }
            message.append("\n");
        }
        
        // 디바이스별 필터링 통계
        message.append("📊 *디바이스별 필터링 통계*\n");
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        
        Map<UUID, List<DeviceMonitoring>> dataByDevice = targetData.stream()
            .filter(m -> m.getDevice() != null)
            .collect(Collectors.groupingBy(m -> m.getDevice().getId()));
        
        int grandTotalDuplicate = 0;
        int grandTotalFilteredBySize = 0;
        
        for (Map.Entry<UUID, List<DeviceMonitoring>> entry : dataByDevice.entrySet()) {
            UUID deviceId = entry.getKey();
            List<DeviceMonitoring> deviceData = entry.getValue();
            String deviceName = deviceData.get(0).getDevice().getName();
            String shortDeviceId = deviceId.toString().substring(0, 8);
            
            int deviceDuplicate = deviceData.stream()
                .map(DeviceMonitoring::getTotalDuplicateImages)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            int deviceFilteredBySize = deviceData.stream()
                .map(DeviceMonitoring::getTotalFilteredBySize)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
            int deviceTotal = deviceDuplicate + deviceFilteredBySize;
            
            grandTotalDuplicate += deviceDuplicate;
            grandTotalFilteredBySize += deviceFilteredBySize;
            
            if (deviceTotal > 0) {
                message.append(String.format("📱 %s (ID: %s)\n", deviceName, shortDeviceId));
                message.append(String.format("  • 중복 이미지: %d건\n", deviceDuplicate));
                message.append(String.format("  • 크기 필터: %d건\n", deviceFilteredBySize));
                message.append(String.format("  • 소계: %d건\n\n", deviceTotal));
            }
        }
        
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append(String.format("📊 *전체 통계*\n"));
        message.append(String.format("• 총 중복 이미지: %d건\n", grandTotalDuplicate));
        message.append(String.format("• 총 크기 필터: %d건\n", grandTotalFilteredBySize));
        message.append(String.format("• 전체 필터링: %d건\n\n", grandTotalDuplicate + grandTotalFilteredBySize));
        
        message.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        message.append("⚠️ 즉시 확인이 필요합니다!");
        
        return message.toString();
    }
    
    /**
     * 개별 알림 포맷팅
     */
    private void formatAlert(StringBuilder message, AlertInfo alert) {
        message.append("• *").append(alert.metricName).append("*\n");
        message.append("  디바이스 ID: ").append(alert.deviceId).append("\n");
        message.append("  현재값: ");
        
        if (alert.unit.equals("%")) {
            message.append(String.format("%.1f%%", alert.currentValue));
        } else {
            message.append(String.format("%.2f%s", alert.currentValue, alert.unit));
        }
        
        message.append(" (전일: ");
        if (alert.unit.equals("%")) {
            message.append(String.format("%.1f%%", alert.previousValue));
        } else {
            message.append(String.format("%.2f%s", alert.previousValue, alert.unit));
        }
        message.append(")\n");
        
        message.append("  임계값: ").append(alert.threshold).append("\n\n");
    }
    
    /**
     * Slack으로 메시지 전송
     */
    private void sendToSlack(String text) {
        log.info("Attempting to send Slack notification...");
        log.debug("Webhook URL configured: {}", monitoringWebhookUrl != null && !monitoringWebhookUrl.isEmpty());
        
        if (monitoringWebhookUrl == null || monitoringWebhookUrl.isEmpty()) {
            log.error("CRITICAL: Monitoring webhook URL is not configured! Cannot send Slack notification.");
            log.error("Please check slack.webhook.monitoring.url in application properties");
            return;
        }
        
        try {
            log.info("Preparing Slack payload...");
            Map<String, Object> payload = new HashMap<>();
            payload.put("text", text);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            log.info("Sending request to Slack webhook...");
            
            restTemplate.postForEntity(monitoringWebhookUrl, request, String.class);
            
            log.info("Successfully sent monitoring report to Slack");
        } catch (Exception e) {
            log.error("Failed to send Slack notification to URL: {}", monitoringWebhookUrl);
            log.error("Error details:", e);
        }
    }
    
    /**
     * 알림 정보 클래스
     */
    private static class AlertInfo {
        String deviceId;  // deviceName을 deviceId로 변경
        String metricName;
        String severity;
        double currentValue;
        double previousValue;
        String threshold;
        String unit;
        
        AlertInfo(String deviceId, String metricName, String severity,
                 double currentValue, double previousValue, String threshold, String unit) {
            this.deviceId = deviceId;
            this.metricName = metricName;
            this.severity = severity;
            this.currentValue = currentValue;
            this.previousValue = previousValue;
            this.threshold = threshold;
            this.unit = unit;
        }
    }
}