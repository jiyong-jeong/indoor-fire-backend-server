package com.alchera.indoor_fire.service.report;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.repository.CameraRepository;
import com.alchera.indoor_fire.database.repository.EventRepository;
import com.alchera.indoor_fire.database.repository.HitlRepository;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.CameraReport;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.service.image.ImageService;
import com.alchera.indoor_fire.service.s3.SpecificS3Service;
import com.alchera.indoor_fire.util.time.KstTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportQueryService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");

    private final EventRepository eventRepository;
    private final HitlRepository hitlRepository;
    private final CameraRepository cameraRepository;
    private final SpecificS3Service specificS3Service;
    private final ImageService imageService;
    private final PrometheusClient prometheusClient;

    // FSIF-1467: 'AI 자동 탐지 / 이번 주 탐지' = yolo+clip 통과분(hitl 기록) 전량.
    // 파이프라인이 2단계로 분리되어, 외부 YOLO 를 통과해 들어온 건 중 CLIP(fire_detected) 까지 통과하면 hitl 에 남고,
    // 그중 카메라 event_threshold 까지 넘은 건만 event 로 승격된다. 따라서 hitl(탐지) >= event(고객 직접 조치) 이며,
    // auto threshold 로 event_threshold 가 오르면 둘의 차이가 벌어진다.
    // inference_log 를 직접 집계하면 정산 부하가 커서, 동일 모수를 담는 hitl 로 집계한다.
    public long countWeeklyDetections(Client client, LocalDateTime start, LocalDateTime end) {
        return hitlRepository.countByClientIdAndDetectedAtBetween(client.getId(), start, end);
    }

    // '고객 직접 조치' = event_threshold 까지 통과해 실제 event 로 생성된 건수 (현행 유지).
    public long countWeeklySelfActions(Client client, LocalDateTime start, LocalDateTime end) {
        return eventRepository.countByClientIdAndEventTimeBetween(client.getId(), start, end);
    }

    // FSIF-1420: 탐지 이벤트가 0건인 카메라는 주간 리포트 목록에서 제외한다.
    // (이벤트 없는 카메라는 대표 이미지도 없어 카드로 표시할 의미가 없으며, 비면 프론트가 empty view 를 노출)
    public List<CameraReport> getCameraReports(Client client, LocalDateTime start, LocalDateTime end) {
        List<Camera> cameras = cameraRepository.findAllByClientForReport(client);
        return cameras.stream()
            .map(cam -> buildCameraReport(cam, start, end))
            .filter(report -> report.getAlarms() > 0)
            .collect(Collectors.toList());
    }

    // 전체 카메라 수(탐지 0건 포함) — '이상 없음' 카운트 산출을 위해 리포트 목록과 별도로 제공한다.
    public int countCamerasForReport(Client client) {
        return cameraRepository.findAllByClientForReport(client).size();
    }

    // prometheusJob 이 빈 문자열인 device 도 미설정으로 보고 제외한다.
    // null 체크만 하면 id='' 에 지표가 전부 null 인 HwUnit 이 생겨 노티에서 '데이터 미수집' 오탐을 낸다(FSIF-1460).
    public List<HwUnit> getHwUnits(List<Device> devices) {
        return devices.stream()
            .filter(Device::hasPrometheusJob)
            .map(this::buildHwUnit)
            .collect(Collectors.toList());
    }

    // FSIF-1467: 카메라 카드의 탐지 수·최초 탐지 시각·대표 이미지 모두 event 테이블(가시 이벤트, 시운전 제외) 기준으로 조회한다.
    private CameraReport buildCameraReport(Camera cam, LocalDateTime start, LocalDateTime end) {
        int count = eventRepository.countAlarmsByCamera(cam.getId(), start, end);

        if (count == 0) {
            return CameraReport.builder()
                .id(cam.getId().toString())
                .name(cam.getName())
                .alarms(0)
                .time("—")
                .image(null)
                .build();
        }

        List<Event> firstEvents = eventRepository.findFirstAlarmByCamera(
            cam.getId(), start, end, PageRequest.of(0, 1));
        // eventTime 은 UTC 저장값이므로 KST 로 변환해 표시한다. (FSIF-1462)
        String time = firstEvents.isEmpty() ? "—"
            : KstTime.formatKst(firstEvents.get(0).getEventTime(), TIME_FORMAT);

        String base64Image = resolveRepresentativeImage(cam, start, end);

        return CameraReport.builder()
            .id(cam.getId().toString())
            .name(cam.getName())
            .alarms(count)
            .time(time)
            .image(base64Image)
            .build();
    }

    private String resolveRepresentativeImage(Camera cam, LocalDateTime start, LocalDateTime end) {
        List<Event> results = eventRepository.findRepresentativeImageEvent(
            cam.getId(), start, end, PageRequest.of(0, 1));

        if (results.isEmpty()) return null;
        String imagePath = results.get(0).getImagePath();
        if (imagePath == null || imagePath.isBlank()) return null;

        try {
            byte[] imageBytes = specificS3Service.getImageByPath(imagePath);
            if (imageBytes == null || imageBytes.length == 0) return null;
            String mimeType = imageService.detectImageType(imageBytes);
            String encoded = Base64.getEncoder().encodeToString(imageBytes);
            return "data:image/" + mimeType + ";base64," + encoded;
        } catch (Exception e) {
            log.warn("Failed to load event image for camera {}: {}", cam.getId(), e.getMessage());
            return null;
        }
    }

    private HwUnit buildHwUnit(Device device) {
        String job = device.getPrometheusJob();
        Double cpu = prometheusClient.getWeeklyAvgCpu(job);
        Double mem = prometheusClient.getWeeklyAvgMem(job);
        String memUsage = prometheusClient.getMemUsageGiB(job);
        String memTotal = prometheusClient.getMemTotalGiB(job);
        Double storage = prometheusClient.getWeeklyAvgStorage(job);
        String storageTotal = prometheusClient.getStorageTotalGiB(job);

        return HwUnit.builder()
            .id(job)
            .cpu(cpu)
            .mem(mem)
            .memUsage(memUsage)
            .memTotal(memTotal)
            .storage(storage)
            .storageTotal(storageTotal)
            .status(ReportStatusCalculator.resolveHwStatus(cpu, mem, storage))
            .build();
    }
}
