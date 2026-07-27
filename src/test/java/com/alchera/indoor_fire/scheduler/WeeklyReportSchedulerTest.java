package com.alchera.indoor_fire.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.service.report.PrometheusClient;
import com.alchera.indoor_fire.service.report.PrometheusClient.TargetHealth;
import com.alchera.indoor_fire.service.report.WeeklyReportBuilder;
import com.alchera.indoor_fire.service.report.WeeklyReportDispatchOutcome.Category;
import com.alchera.indoor_fire.service.report.WeeklyReportDispatchSummary;
import com.alchera.indoor_fire.service.report.WeeklyReportEmailService;
import com.alchera.indoor_fire.service.report.WeeklyReportHistoryService;
import com.alchera.indoor_fire.service.report.WeeklyReportSendResult;
import com.alchera.indoor_fire.service.report.WeeklyReportSummaryNotifier;

@ExtendWith(MockitoExtension.class)
@DisplayName("주간 리포트 스케줄러 — 시운전 제외 및 데이터 미수집 미발송(FSIF-1445/1464)")
class WeeklyReportSchedulerTest {

  @Mock private ClientRepository clientRepository;
  @Mock private DeviceRepository deviceRepository;
  @Mock private UserRepository userRepository;
  @Mock private WeeklyReportBuilder weeklyReportBuilder;
  @Mock private WeeklyReportEmailService weeklyReportEmailService;
  @Mock private WeeklyReportHistoryService weeklyReportHistoryService;
  @Mock private WeeklyReportSummaryNotifier weeklyReportSummaryNotifier;
  @Mock private PrometheusClient prometheusClient;

  @InjectMocks private WeeklyReportScheduler scheduler;

  private final LocalDate start = LocalDate.of(2026, 6, 26);
  private final LocalDate end = LocalDate.of(2026, 7, 2);

  private Client client(String name, boolean commissioning) {
    Client c = new Client(name, name + "-현장");
    c.setId(UUID.randomUUID());
    c.setIsCommissioningMode(commissioning);
    return c;
  }

  private Device device(String name, String job) {
    Device d = new Device();
    d.setName(name);
    d.setPrometheusJob(job);
    return d;
  }

  private HwUnit hw(String job, Double cpu, Double mem, Double storage) {
    return HwUnit.builder().id(job).cpu(cpu).mem(mem).storage(storage).build();
  }

  @Test
  @DisplayName("시운전 고객사는 이메일을 발송하지 않고(dispatch 미호출) 발송 결과 요약에서도 제외된다")
  void commissioningClientsAreNotDispatchedNorSummarized() {
    Client normal = client("일반사", false);
    Client commissioning = client("시운전사", true);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(normal, commissioning));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any())).thenReturn(List.of());
    when(userRepository.findByClientAndIsActiveTrueAndIsDeletedFalse(any())).thenReturn(List.of());
    when(weeklyReportBuilder.build(any(), any(), any())).thenReturn(WeeklyReportDto.builder().build());
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(true, Set.of()));
    when(weeklyReportEmailService.send(any(), any()))
        .thenReturn(WeeklyReportSendResult.builder().status(ReportSendStatus.SUCCESS).build());

    scheduler.sendReports(start, end);

    // 시운전 고객사는 리포트 생성·이메일 발송이 전혀 일어나지 않는다 → 일반사 1건만 build/send.
    verify(weeklyReportBuilder).build(any(), any(), any());
    verify(weeklyReportEmailService).send(any(), any());

    ArgumentCaptor<WeeklyReportDispatchSummary> captor =
        ArgumentCaptor.forClass(WeeklyReportDispatchSummary.class);
    verify(weeklyReportSummaryNotifier).notifyResult(captor.capture());

    WeeklyReportDispatchSummary summary = captor.getValue();
    assertThat(summary.getOutcomes()).hasSize(1);
    assertThat(summary.getOutcomes()).singleElement()
        .satisfies(o -> assertThat(o.getClientName()).isEqualTo("일반사-현장"));
  }

  @Test
  @DisplayName("데이터 미수집 고객사(7일 지표 null + target down)는 이메일 미발송하고 요약에 미수집으로 표기된다")
  void skipsNoDataClientAndReportsInSummary() {
    Client noData = client("미수집사", false);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(noData));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any()))
        .thenReturn(List.of(device("죽은장비", "job-dead")));
    when(weeklyReportBuilder.build(any(), any(), any()))
        .thenReturn(WeeklyReportDto.builder().hwUnits(List.of(hw("job-dead", null, null, null))).build());
    // Prometheus 는 정상(다른 job 이 up) 이고 job-dead 만 down → 신호 (b) 도 미수집 → 이 고객사만 제외.
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(true, Set.of("job-alive-elsewhere")));

    scheduler.sendReports(start, end);

    // 이메일 발송·히스토리 기록은 일어나지 않는다(완전 미발송).
    verify(weeklyReportEmailService, never()).send(any(), any());
    verify(weeklyReportHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(), any());

    ArgumentCaptor<WeeklyReportDispatchSummary> captor =
        ArgumentCaptor.forClass(WeeklyReportDispatchSummary.class);
    verify(weeklyReportSummaryNotifier).notifyResult(captor.capture());

    WeeklyReportDispatchSummary summary = captor.getValue();
    assertThat(summary.getOutcomes()).hasSize(1);
    assertThat(summary.byCategory(Category.SKIPPED_NO_DATA)).singleElement()
        .satisfies(o -> {
          assertThat(o.getClientName()).isEqualTo("미수집사-현장");
          assertThat(o.getUndetectedDevices()).containsExactly("죽은장비");
        });
  }

  @Test
  @DisplayName("모니터링 대상 device 가 없는 '판정제외' 고객사는 empty HW view 발송을 막기 위해 미발송하고 요약에 표기된다(FSIF-1464 후속)")
  void skipsClientWithNoMonitoredDevice() {
    Client unmonitored = client("판정제외사", false);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(unmonitored));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any()))
        .thenReturn(List.of(device("미설정장비", null)));
    // prometheusJob 미설정 → getHwUnits 가 유닛을 만들지 않아 hwUnits 가 비어 empty HW view 로 발송된다.
    when(weeklyReportBuilder.build(any(), any(), any()))
        .thenReturn(WeeklyReportDto.builder().build());
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(true, Set.of("job-alive-elsewhere")));

    scheduler.sendReports(start, end);

    verify(weeklyReportEmailService, never()).send(any(), any());
    verify(weeklyReportHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(), any());

    ArgumentCaptor<WeeklyReportDispatchSummary> captor =
        ArgumentCaptor.forClass(WeeklyReportDispatchSummary.class);
    verify(weeklyReportSummaryNotifier).notifyResult(captor.capture());

    WeeklyReportDispatchSummary summary = captor.getValue();
    // 모니터링 device 가 전무한 '판정 제외' 고객사는 '데이터 미수집'과 별도 버킷(SKIPPED_UNASSIGNED)으로 집계된다(2026-07-14 재분류).
    assertThat(summary.byCategory(Category.SKIPPED_NO_DATA)).isEmpty();
    assertThat(summary.byCategory(Category.SKIPPED_UNASSIGNED)).singleElement()
        .satisfies(o -> {
          assertThat(o.getClientName()).isEqualTo("판정제외사-현장");
          assertThat(o.getUndetectedDevices()).containsExactly("미설정장비");
        });
  }

  @Test
  @DisplayName("target 이 up 이면 7일 지표가 null 이어도(최근 수집 시작) 발송한다")
  void sendsWhenTargetUpEvenIfSevenDayNull() {
    Client fresh = client("신규사", false);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(fresh));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any()))
        .thenReturn(List.of(device("신규장비", "job-fresh")));
    when(userRepository.findByClientAndIsActiveTrueAndIsDeletedFalse(any())).thenReturn(List.of());
    when(weeklyReportBuilder.build(any(), any(), any()))
        .thenReturn(WeeklyReportDto.builder().hwUnits(List.of(hw("job-fresh", null, null, null))).build());
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(true, Set.of("job-fresh")));
    when(weeklyReportEmailService.send(any(), any()))
        .thenReturn(WeeklyReportSendResult.builder().status(ReportSendStatus.SKIPPED).build());

    scheduler.sendReports(start, end);

    verify(weeklyReportEmailService).send(any(), any());
  }

  @Test
  @DisplayName("Prometheus 조회 실패(reachable=false)면 미수집 판정을 보류하고 발송을 유지한다")
  void keepsSendingWhenPrometheusUnreachable() {
    Client any = client("장애중사", false);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(any));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any()))
        .thenReturn(List.of(device("장비", "job-x")));
    when(userRepository.findByClientAndIsActiveTrueAndIsDeletedFalse(any())).thenReturn(List.of());
    when(weeklyReportBuilder.build(any(), any(), any()))
        .thenReturn(WeeklyReportDto.builder().hwUnits(List.of(hw("job-x", null, null, null))).build());
    // 전체 조회 실패 — 신호 (b) 신뢰 불가 → 판정 보류
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(false, Set.of()));
    when(weeklyReportEmailService.send(any(), any()))
        .thenReturn(WeeklyReportSendResult.builder().status(ReportSendStatus.SKIPPED).build());

    scheduler.sendReports(start, end);

    verify(weeklyReportEmailService).send(any(), any());
  }

  @Test
  @DisplayName("조회는 됐으나 up 인 target 이 하나도 없으면(전체 스크레이프 장애 추정) 미수집 판정을 보류하고 발송을 유지한다")
  void keepsSendingWhenNoTargetIsUp() {
    // reachable=true 지만 healthyJobs 가 비어 있음: "Prometheus 는 살아있으나 전 타깃 down".
    // reachable 만 보던 기존 안전장치는 이 모드를 놓쳐 다수 고객사를 조용히 미발송했다(FSIF-1464 리뷰 반영).
    Client any = client("전체스크레이프장애사", false);
    when(clientRepository.findAllActiveClients()).thenReturn(List.of(any));
    when(deviceRepository.findByClientAndIsDeletedIsFalse(any()))
        .thenReturn(List.of(device("장비", "job-x")));
    when(userRepository.findByClientAndIsActiveTrueAndIsDeletedFalse(any())).thenReturn(List.of());
    when(weeklyReportBuilder.build(any(), any(), any()))
        .thenReturn(WeeklyReportDto.builder().hwUnits(List.of(hw("job-x", null, null, null))).build());
    when(prometheusClient.getTargetHealth()).thenReturn(new TargetHealth(true, Set.of()));
    when(weeklyReportEmailService.send(any(), any()))
        .thenReturn(WeeklyReportSendResult.builder().status(ReportSendStatus.SKIPPED).build());

    scheduler.sendReports(start, end);

    verify(weeklyReportEmailService).send(any(), any());
  }
}
