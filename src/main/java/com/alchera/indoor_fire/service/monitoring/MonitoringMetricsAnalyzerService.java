package com.alchera.indoor_fire.service.monitoring;

import com.alchera.indoor_fire.database.entity.DeviceMonitoring;
import com.alchera.indoor_fire.database.repository.DeviceMonitoringRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class MonitoringMetricsAnalyzerService {

    private final DeviceMonitoringRepository deviceMonitoringRepository;
    
    public static class MetricAlert {
        public String deviceName;
        public String metricName;
        public String severity;
        public double currentValue;
        public double previousValue;
        public double changeRate;
        public String threshold;
        
        public MetricAlert(String deviceName, String metricName, String severity, 
                          double currentValue, double previousValue, String threshold) {
            this.deviceName = deviceName;
            this.metricName = metricName;
            this.severity = severity;
            this.currentValue = currentValue;
            this.previousValue = previousValue;
            this.changeRate = ((currentValue - previousValue) / previousValue) * 100;
            this.threshold = threshold;
        }
    }
    
    public static class DailyMetricsReport {
        public LocalDate reportDate;
        public List<MetricAlert> alerts = new ArrayList<>();
        public Map<String, List<MetricAlert>> alertsBySeverity = new HashMap<>();
        public int totalDevicesAnalyzed;
        public int devicesWithIssues;
        
        public void categorizeAlerts() {
            alertsBySeverity = alerts.stream()
                .collect(Collectors.groupingBy(a -> a.severity));
        }
    }
    
    /**
     * 일일 모니터링 메트릭 분석
     */
    public DailyMetricsReport analyzeDailyMetrics(LocalDate targetDate) {
        log.info("Starting daily metrics analysis for date: {}", targetDate);
        
        DailyMetricsReport report = new DailyMetricsReport();
        report.reportDate = targetDate;
        
        // 어제와 오늘의 데이터 조회 시간 범위 설정
        LocalDateTime todayStart = targetDate.atStartOfDay();
        LocalDateTime todayEnd = targetDate.atTime(LocalTime.MAX);
        LocalDateTime yesterdayStart = targetDate.minusDays(1).atStartOfDay();
        LocalDateTime yesterdayEnd = targetDate.minusDays(1).atTime(LocalTime.MAX);
        
        // 모든 디바이스의 모니터링 데이터 조회
        List<DeviceMonitoring> todayData = deviceMonitoringRepository
            .findByCreatedAtBetween(todayStart, todayEnd);
        List<DeviceMonitoring> yesterdayData = deviceMonitoringRepository
            .findByCreatedAtBetween(yesterdayStart, yesterdayEnd);
        
        // 디바이스별로 그룹화
        Map<UUID, List<DeviceMonitoring>> todayByDevice = groupByDevice(todayData);
        Map<UUID, List<DeviceMonitoring>> yesterdayByDevice = groupByDevice(yesterdayData);
        
        report.totalDevicesAnalyzed = todayByDevice.size();
        Set<String> devicesWithAlerts = new HashSet<>();
        
        // 각 디바이스별로 메트릭 비교
        for (Map.Entry<UUID, List<DeviceMonitoring>> entry : todayByDevice.entrySet()) {
            UUID deviceId = entry.getKey();
            List<DeviceMonitoring> todayMonitoring = entry.getValue();
            List<DeviceMonitoring> yesterdayMonitoring = yesterdayByDevice.get(deviceId);
            
            if (todayMonitoring.isEmpty() || yesterdayMonitoring == null || yesterdayMonitoring.isEmpty()) {
                continue;
            }
            
            // 평균값 계산
            DeviceMonitoring todayAvg = calculateAverageMetrics(todayMonitoring);
            DeviceMonitoring yesterdayAvg = calculateAverageMetrics(yesterdayMonitoring);
            
            String deviceName = todayMonitoring.get(0).getDevice().getName();
            
            // 1. 프레임 캡쳐 성공률 체크 (75% 미만 = High)
            if (todayAvg.getAvgFrameCaptureSuccessRate() != null && 
                todayAvg.getAvgFrameCaptureSuccessRate() < 75.0) {
                report.alerts.add(new MetricAlert(
                    deviceName, 
                    "프레임 캡쳐 성공률",
                    "High",
                    todayAvg.getAvgFrameCaptureSuccessRate(),
                    yesterdayAvg.getAvgFrameCaptureSuccessRate() != null ? 
                        yesterdayAvg.getAvgFrameCaptureSuccessRate() : 100.0,
                    "75% 미만"
                ));
                devicesWithAlerts.add(deviceName);
            }
            
            // 2. 프레임 캡쳐 처리 시간 체크 (2초 이상 = Medium)
            if (todayAvg.getAvgProcessingTimeMs() != null && 
                todayAvg.getAvgProcessingTimeMs() >= 2000) {
                report.alerts.add(new MetricAlert(
                    deviceName,
                    "프레임 캡쳐 처리 시간",
                    "Medium",
                    todayAvg.getAvgProcessingTimeMs() / 1000.0, // ms를 초로 변환
                    yesterdayAvg.getAvgProcessingTimeMs() != null ? 
                        yesterdayAvg.getAvgProcessingTimeMs() / 1000.0 : 0.0,
                    "2초 이상"
                ));
                devicesWithAlerts.add(deviceName);
            }
            
            // 3. YOLO 화재 감지 시간 체크 (1초 이상 = Medium)
            if (todayAvg.getAvgFireDetectionTimeMs() != null && 
                todayAvg.getAvgFireDetectionTimeMs() >= 1000) {
                report.alerts.add(new MetricAlert(
                    deviceName,
                    "YOLO 화재 감지 시간",
                    "Medium",
                    todayAvg.getAvgFireDetectionTimeMs() / 1000.0,
                    yesterdayAvg.getAvgFireDetectionTimeMs() != null ? 
                        yesterdayAvg.getAvgFireDetectionTimeMs() / 1000.0 : 0.0,
                    "1초 이상"
                ));
                devicesWithAlerts.add(deviceName);
            }
            
            // 4. YOLO 비식별화 시간 체크 (1초 이상 = Medium)
            if (todayAvg.getAvgAnonymizationTimeMs() != null && 
                todayAvg.getAvgAnonymizationTimeMs() >= 1000) {
                report.alerts.add(new MetricAlert(
                    deviceName,
                    "YOLO 비식별화 시간",
                    "Medium",
                    todayAvg.getAvgAnonymizationTimeMs() / 1000.0,
                    yesterdayAvg.getAvgAnonymizationTimeMs() != null ? 
                        yesterdayAvg.getAvgAnonymizationTimeMs() / 1000.0 : 0.0,
                    "1초 이상"
                ));
                devicesWithAlerts.add(deviceName);
            }
        }
        
        report.devicesWithIssues = devicesWithAlerts.size();
        report.categorizeAlerts();
        
        log.info("Daily metrics analysis completed. Found {} alerts across {} devices", 
                report.alerts.size(), report.devicesWithIssues);
        
        return report;
    }
    
    private Map<UUID, List<DeviceMonitoring>> groupByDevice(List<DeviceMonitoring> monitoringList) {
        return monitoringList.stream()
            .collect(Collectors.groupingBy(m -> m.getDevice().getId()));
    }
    
    private DeviceMonitoring calculateAverageMetrics(List<DeviceMonitoring> monitoringList) {
        DeviceMonitoring avg = new DeviceMonitoring();
        
        // 프레임 캡쳐 성공률 평균
        avg.setAvgFrameCaptureSuccessRate(
            monitoringList.stream()
                .filter(m -> m.getAvgFrameCaptureSuccessRate() != null)
                .mapToDouble(DeviceMonitoring::getAvgFrameCaptureSuccessRate)
                .average()
                .orElse(0.0)
        );
        
        // 처리 시간 평균
        avg.setAvgProcessingTimeMs(
            monitoringList.stream()
                .filter(m -> m.getAvgProcessingTimeMs() != null)
                .mapToDouble(DeviceMonitoring::getAvgProcessingTimeMs)
                .average()
                .orElse(0.0)
        );
        
        // 화재 감지 시간 평균
        avg.setAvgFireDetectionTimeMs(
            monitoringList.stream()
                .filter(m -> m.getAvgFireDetectionTimeMs() != null)
                .mapToDouble(DeviceMonitoring::getAvgFireDetectionTimeMs)
                .average()
                .orElse(0.0)
        );
        
        // 비식별화 시간 평균
        avg.setAvgAnonymizationTimeMs(
            monitoringList.stream()
                .filter(m -> m.getAvgAnonymizationTimeMs() != null)
                .mapToDouble(DeviceMonitoring::getAvgAnonymizationTimeMs)
                .average()
                .orElse(0.0)
        );
        
        return avg;
    }
}