package com.alchera.indoor_fire.dto.report;

import java.util.List;

import com.alchera.indoor_fire.database.types.ReportOverallStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeeklyReportDto {

    private Meta meta;
    private List<HwUnit> hwUnits;
    private List<CameraReport> cameras;

    @Builder.Default
    private List<Object> updates = List.of();

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Meta {
        private String siteName;
        private String periodStart;
        private String periodEnd;
        private int totalCameras;
        // '이번 주 탐지' — 기간 내 HITL 발생 건수.
        // FSIF-1466 으로 SPECIAL_CARE 라우팅이 비활성화되어 신규 탐지는 HITL 을 경유하지 않는다(기존 HITL row 만 집계).
        private long weeklyDetectionCount;
        // '고객 직접 조치' — 기간 내 event 테이블로 넘어간 건수
        private long weeklySelfActionCount;
        // 리포트 종합 상태 (HW 상태 + 직접 조치 건수 기반) — ReportStatusCalculator 참조
        private ReportOverallStatus reportStatus;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HwUnit {
        private String id;
        private Double cpu;
        private Double mem;
        private String memUsage;
        private String memTotal;
        private Double storage;
        private String storageTotal;
        private String status;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CameraReport {
        private String id;
        private String name;
        private int alarms;
        private String time;
        private String image;
    }
}
