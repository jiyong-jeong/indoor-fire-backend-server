package com.alchera.indoor_fire.service.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.CameraReport;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.Meta;
import com.alchera.indoor_fire.util.time.KstTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportBuilder {

    private final ClientRepository clientRepository;
    private final DeviceRepository deviceRepository;
    private final WeeklyReportQueryService queryService;

    public WeeklyReportDto build(UUID clientId, LocalDate startDate, LocalDate endDate) {
        Client client = clientRepository.findByIdAndIsActiveIsTrueAndIsDeletedFalse(clientId);
        if (client == null) {
            throw new IllegalArgumentException("Client not found: " + clientId);
        }

        List<Device> devices = deviceRepository.findByClientAndIsDeletedIsFalse(client);

        // 리포트 대상 기간은 KST 날짜지만 detectedAt/eventTime 은 UTC 로 저장되므로,
        // KST 하루 경계를 UTC 로 환산해 조회 범위가 9시간 어긋나지 않게 한다. (FSIF-1462)
        LocalDateTime start = KstTime.kstStartOfDayToUtc(startDate);
        LocalDateTime end = KstTime.kstEndOfDayToUtc(endDate);

        List<CameraReport> cameras = queryService.getCameraReports(client, start, end);
        List<HwUnit> hwUnits = queryService.getHwUnits(devices);

        long weeklyDetectionCount = queryService.countWeeklyDetections(client, start, end);
        long weeklySelfActionCount = queryService.countWeeklySelfActions(client, start, end);
        ReportOverallStatus reportStatus = ReportStatusCalculator.calculateOverall(hwUnits, weeklySelfActionCount);

        Meta meta = Meta.builder()
            .siteName(client.getDescription())
            .periodStart(startDate.toString())
            .periodEnd(endDate.toString())
            .totalCameras(queryService.countCamerasForReport(client))
            .weeklyDetectionCount(weeklyDetectionCount)
            .weeklySelfActionCount(weeklySelfActionCount)
            .reportStatus(reportStatus)
            .build();

        log.info("Built weekly report for client={}({}), period={} ~ {}, cameras={}, hwUnits={}",
            client.getName(), client.getDescription(), startDate, endDate, cameras.size(), hwUnits.size());

        return WeeklyReportDto.builder()
            .meta(meta)
            .hwUnits(hwUnits)
            .cameras(cameras)
            .build();
    }
}
