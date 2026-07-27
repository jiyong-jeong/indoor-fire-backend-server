package com.alchera.indoor_fire.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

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

@ExtendWith(MockitoExtension.class)
@DisplayName("WeeklyReportQueryService — event 기준 집계(FSIF-1467) · 탐지 0건 카메라 제외(FSIF-1420) · hwUnits 필터")
class WeeklyReportQueryServiceTest {

  @Mock private EventRepository eventRepository;
  @Mock private HitlRepository hitlRepository;
  @Mock private CameraRepository cameraRepository;
  @Mock private SpecificS3Service specificS3Service;
  @Mock private ImageService imageService;
  @Mock private PrometheusClient prometheusClient;

  private WeeklyReportQueryService service;

  private final Client client = new Client("site", "현장");
  private final LocalDateTime start = LocalDateTime.of(2026, 6, 22, 0, 0);
  private final LocalDateTime end = LocalDateTime.of(2026, 6, 28, 23, 59, 59);

  @BeforeEach
  void setUp() {
    service = new WeeklyReportQueryService(
        eventRepository, hitlRepository, cameraRepository,
        specificS3Service, imageService, prometheusClient);
  }

  private Camera camera(String name) {
    Camera cam = new Camera();
    cam.setId(UUID.randomUUID());
    cam.setName(name);
    return cam;
  }

  private Device device(String name, String job) {
    Device d = new Device();
    d.setName(name);
    d.setPrometheusJob(job);
    return d;
  }

  @Test
  @DisplayName("탐지 이벤트가 0건인 카메라는 리포트 목록에서 제외된다")
  void excludesCamerasWithZeroDetections() {
    Camera detected = camera("탐지카메라");
    Camera silent = camera("이상없음카메라");
    when(cameraRepository.findAllByClientForReport(client)).thenReturn(List.of(detected, silent));

    when(eventRepository.countAlarmsByCamera(eq(detected.getId()), any(), any())).thenReturn(3);
    when(eventRepository.countAlarmsByCamera(eq(silent.getId()), any(), any())).thenReturn(0);
    // 탐지 카메라의 시각/대표 이미지 조회는 비어 있어도 무방 (time="—", image=null)
    when(eventRepository.findFirstAlarmByCamera(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());
    when(eventRepository.findRepresentativeImageEvent(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());

    List<CameraReport> reports = service.getCameraReports(client, start, end);

    assertThat(reports).hasSize(1);
    assertThat(reports.get(0).getName()).isEqualTo("탐지카메라");
    assertThat(reports.get(0).getAlarms()).isEqualTo(3);
  }

  @Test
  @DisplayName("모든 카메라가 탐지 0건이면 빈 목록을 반환한다")
  void returnsEmptyWhenAllSilent() {
    Camera a = camera("A");
    Camera b = camera("B");
    when(cameraRepository.findAllByClientForReport(client)).thenReturn(List.of(a, b));
    when(eventRepository.countAlarmsByCamera(any(), any(), any())).thenReturn(0);

    assertThat(service.getCameraReports(client, start, end)).isEmpty();
  }

  @Test
  @DisplayName("countCamerasForReport 는 탐지 0건 포함 전체 카메라 수를 반환한다")
  void countIncludesSilentCameras() {
    when(cameraRepository.findAllByClientForReport(client))
        .thenReturn(List.of(camera("A"), camera("B"), camera("C")));

    assertThat(service.countCamerasForReport(client)).isEqualTo(3);
  }

  @Test
  @DisplayName("countWeeklyDetections 는 hitl(yolo+clip 통과분) 기준으로 집계한다 (FSIF-1467)")
  void weeklyDetectionsCountsHitl() {
    when(hitlRepository.countByClientIdAndDetectedAtBetween(eq(client.getId()), any(), any())).thenReturn(9L);

    long count = service.countWeeklyDetections(client, start, end);

    assertThat(count).isEqualTo(9L);
    verify(hitlRepository).countByClientIdAndDetectedAtBetween(eq(client.getId()), any(), any());
  }

  @Test
  @DisplayName("countWeeklySelfActions 는 event 테이블 기준으로 집계한다 (현행 유지)")
  void weeklySelfActionsCountsEvents() {
    when(eventRepository.countByClientIdAndEventTimeBetween(eq(client.getId()), any(), any())).thenReturn(4L);

    assertThat(service.countWeeklySelfActions(client, start, end)).isEqualTo(4L);
    verify(eventRepository).countByClientIdAndEventTimeBetween(eq(client.getId()), any(), any());
  }

  @Test
  @DisplayName("탐지(hitl)는 고객 직접 조치(event)보다 크거나 같다 — event 는 threshold 통과 부분집합 (FSIF-1467)")
  void detectionIsGreaterOrEqualToSelfAction() {
    when(hitlRepository.countByClientIdAndDetectedAtBetween(eq(client.getId()), any(), any())).thenReturn(12L);
    when(eventRepository.countByClientIdAndEventTimeBetween(eq(client.getId()), any(), any())).thenReturn(7L);

    long detections = service.countWeeklyDetections(client, start, end);
    long selfActions = service.countWeeklySelfActions(client, start, end);

    assertThat(detections).isGreaterThanOrEqualTo(selfActions);
    assertThat(detections).isEqualTo(12L);
    assertThat(selfActions).isEqualTo(7L);
  }

  @Test
  @DisplayName("최초 탐지 시각은 UTC 저장값을 KST(+9h)로 변환해 표시한다 (FSIF-1462)")
  void detectionTimeShownInKst() {
    Camera detected = camera("탐지카메라");
    when(cameraRepository.findAllByClientForReport(client)).thenReturn(List.of(detected));
    when(eventRepository.countAlarmsByCamera(eq(detected.getId()), any(), any())).thenReturn(1);

    Event event = new Event();
    event.setEventTime(LocalDateTime.of(2026, 6, 22, 23, 30, 0)); // UTC → KST 2026.06.23 08:30
    when(eventRepository.findFirstAlarmByCamera(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of(event));
    when(eventRepository.findRepresentativeImageEvent(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());

    List<CameraReport> reports = service.getCameraReports(client, start, end);

    assertThat(reports).hasSize(1);
    assertThat(reports.get(0).getTime()).isEqualTo("2026.06.23 08:30");
  }

  @Test
  @DisplayName("prometheusJob 이 null/빈 문자열인 device 는 hwUnits 에서 제외하고 Prometheus 를 조회하지 않는다 (FSIF-1460)")
  void hwUnitsExcludeBlankPrometheusJob() {
    Device assigned = device("dev-assigned", "job-1");
    Device blank = device("dev-blank", "");
    Device unset = device("dev-unset", null);
    when(prometheusClient.getWeeklyAvgCpu("job-1")).thenReturn(10.0);

    List<HwUnit> units = service.getHwUnits(List.of(assigned, blank, unset));

    assertThat(units).hasSize(1);
    assertThat(units.get(0).getId()).isEqualTo("job-1");
    // 빈 문자열 job 으로 Prometheus 를 조회하면 결과 없는 쿼리가 나가고 null 지표 HwUnit 이 생긴다
    verify(prometheusClient, never()).getWeeklyAvgCpu("");
    verify(prometheusClient, never()).getWeeklyAvgCpu(null);
  }

  @Test
  @DisplayName("카메라별 카운트·최초 탐지 시각·대표 이미지 모두 event 기준으로 조회한다 (FSIF-1467)")
  void cameraReportUsesEventSource() {
    Camera detected = camera("탐지카메라");
    when(cameraRepository.findAllByClientForReport(client)).thenReturn(List.of(detected));
    when(eventRepository.countAlarmsByCamera(eq(detected.getId()), any(), any())).thenReturn(2);
    when(eventRepository.findFirstAlarmByCamera(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());
    when(eventRepository.findRepresentativeImageEvent(eq(detected.getId()), any(), any(), any(Pageable.class)))
        .thenReturn(List.of());

    List<CameraReport> reports = service.getCameraReports(client, start, end);

    assertThat(reports).hasSize(1);
    assertThat(reports.get(0).getAlarms()).isEqualTo(2);
    verify(eventRepository).findFirstAlarmByCamera(
        eq(detected.getId()), any(), any(), any(Pageable.class));
    verify(eventRepository).findRepresentativeImageEvent(
        eq(detected.getId()), any(), any(), any(Pageable.class));
  }
}
