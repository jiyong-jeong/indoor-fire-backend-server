package com.alchera.indoor_fire.service.report;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;
import com.alchera.indoor_fire.service.report.PrometheusClient.TargetHealth;

import lombok.Getter;

/**
 * 주간 리포트 발송 전, 고객사가 '데이터 미수집' 상태인지 판정한다(FSIF-1464).
 *
 * 미수집 고객사에 리포트를 보내면 하드웨어 리소스 영역이 empty view 로 발송되므로, 발송 대상에서 아예 제외한다.
 *
 * 판정 기준(담당자 답변):
 *  - 신호 (a) 직전 7일 CPU/Mem/Storage 평균이 모두 null (수집된 지표 없음)
 *  - 신호 (b) Prometheus target health 가 up 이 아님 (실시간 수집 안 됨)
 *  - device 미수집 = (a) AND (b). "5분이라도 데이터가 있으면 발송"이므로, 지표가 있거나 target 이 up 이면 수집으로 본다.
 *  - 고객사 제외 = prometheusJob 이 설정된 device 중 하나라도 미수집이면(부분 미수집) 발송 대상에서 제외.
 *
 * prometheusJob 미설정 device 는 애초에 모니터링 대상이 아니므로 개별 device 판정에서는 제외한다.
 * 삭제된 device(is_deleted 플래그 또는 소프트삭제 rename 마커 "_deleted_")도 제외한다({@link WeeklyReportDispatchOutcome} 와 동일 규칙).
 *
 * '판정제외' 고객사 제외(FSIF-1464 후속·담당자 옵션 A): device 는 있으나 모니터링 대상(prometheusJob) device 가 하나도 없는
 * 고객사는 HW 리소스 유닛이 아예 생성되지 않아(리포트 템플릿상 chartUnits 0개) 항상 empty HW view 로 발송된다.
 * 이는 이 이슈가 막으려던 CS 케이스 그 자체이므로, 이런 고객사도 미수집과 동일하게 발송 대상에서 제외한다.
 * 이 제외는 실시간 수집 상태가 아니라 '모니터링 대상 부재'라는 구조적 사실에 근거하므로 Prometheus health 와 무관하게 적용한다
 * (전체 스크레이프 장애로 인한 오탐이 아니다). device 가 아예 없는 고객사는 기존 동작을 유지하기 위해 제외하지 않는다.
 *
 * 안전장치(fail-open): target health 신호를 신뢰할 수 없으면(조회 실패이거나 up 인 job 이 하나도 없음 —
 * {@link TargetHealth#hasHealthySignal()} 이 false) 판정을 보류한다(= 발송 유지). up 인 target 이 하나도 없다는 것은
 * 특정 고객사만 down 이라기보다 전체 스크레이프 장애("Prometheus 는 살아있으나 전 타깃 down" 포함)일 가능성이 높아,
 * 이때 down 신호를 그대로 믿으면 다수 고객사 리포트가 조용히 미발송된다. 반대로 up 인 job 이 하나라도 있으면
 * Prometheus 는 정상 동작 중이라 개별 device 의 down 을 신뢰할 수 있다(FSIF-1464 리뷰 반영).
 */
public final class NoDataClientEvaluator {

  private NoDataClientEvaluator() {}

  @Getter
  public static class NoDataDecision {
    private final boolean noData;
    /**
     * 미발송 사유가 '판정 제외'(모니터링 device 전무 — prometheusJob 미설정)인지 여부.
     * true 면 판정 제외, false(+noData) 면 '데이터 미수집'(job 있으나 무데이터). 발송 요약 노티 분류에 사용한다(FSIF-1464).
     */
    private final boolean unassigned;
    private final List<String> noDataDevices;

    NoDataDecision(boolean noData, boolean unassigned, List<String> noDataDevices) {
      this.noData = noData;
      this.unassigned = unassigned;
      this.noDataDevices = noDataDevices;
    }
  }

  public static NoDataDecision evaluate(List<Device> devices, WeeklyReportDto reportDto, TargetHealth health) {
    List<String> noDataDevices = new ArrayList<>();

    // '판정제외' 고객사: device 는 있으나 모니터링 대상(prometheusJob) device 가 하나도 없어 HW 섹션이 항상 비면,
    // 미수집과 동일하게 발송 제외한다(FSIF-1464 후속·옵션 A). 구조적 사실이므로 health 와 무관하게 먼저 판정한다.
    if (hasActiveDevice(devices) && !hasMonitoredDevice(devices) && hwSectionEmpty(reportDto)) {
      for (Device device : devices) {
        if (device != null && !isDeleted(device)) {
          noDataDevices.add(nameOf(device));
        }
      }
      // 모니터링 device 가 전무한 '판정 제외' 케이스 — 요약 노티에서 '데이터 미수집'과 별도 버킷으로 집계한다(FSIF-1464).
      return new NoDataDecision(true, true, noDataDevices);
    }

    // 신호 (b) 를 신뢰할 수 없으면(조회 실패이거나 up 인 job 이 하나도 없어 전체 스크레이프 장애로 추정)
    // 미수집을 단정할 수 없으므로 판정 보류 → 발송 유지(fail-open).
    if (health == null || !health.hasHealthySignal()) {
      return new NoDataDecision(false, false, noDataDevices);
    }

    Set<String> nullHwJobs = nullHwJobs(reportDto);
    Set<String> healthyJobs = health.healthyJobs();

    if (devices != null) {
      for (Device device : devices) {
        if (device == null || isDeleted(device) || !device.hasPrometheusJob()) {
          continue;
        }
        String job = device.getPrometheusJob();
        boolean hwNull = nullHwJobs.contains(job);        // (a) 7일 평균 지표 없음
        boolean collecting = healthyJobs.contains(job);   // (b) target up
        if (hwNull && !collecting) {
          noDataDevices.add(nameOf(device));
        }
      }
    }

    // 모니터링 device 가 하나라도 있는 고객사이므로 '데이터 미수집'(job 있으나 무데이터)으로 분류한다(unassigned=false).
    return new NoDataDecision(!noDataDevices.isEmpty(), false, noDataDevices);
  }

  /** 삭제되지 않은 device 가 하나라도 있는지. device 가 전혀 없는 고객사는 '판정제외' 제외 대상이 아니다(기존 동작 유지). */
  private static boolean hasActiveDevice(List<Device> devices) {
    if (devices == null) {
      return false;
    }
    for (Device device : devices) {
      if (device != null && !isDeleted(device)) {
        return true;
      }
    }
    return false;
  }

  /** 모니터링 대상(prometheusJob 설정, 삭제되지 않음) device 가 하나라도 있는지. */
  private static boolean hasMonitoredDevice(List<Device> devices) {
    if (devices == null) {
      return false;
    }
    for (Device device : devices) {
      if (device != null && !isDeleted(device) && device.hasPrometheusJob()) {
        return true;
      }
    }
    return false;
  }

  /** 리포트 HW 섹션이 empty view 로 렌더되는지: cpu 값이 있는 유닛이 하나도 없으면 empty(템플릿의 chartUnits 필터와 동일). */
  private static boolean hwSectionEmpty(WeeklyReportDto reportDto) {
    if (reportDto == null || reportDto.getHwUnits() == null) {
      return true;
    }
    for (HwUnit unit : reportDto.getHwUnits()) {
      if (unit.getCpu() != null) {
        return false;
      }
    }
    return true;
  }

  private static Set<String> nullHwJobs(WeeklyReportDto reportDto) {
    Set<String> jobs = new HashSet<>();
    if (reportDto == null || reportDto.getHwUnits() == null) {
      return jobs;
    }
    for (HwUnit unit : reportDto.getHwUnits()) {
      if (unit.getCpu() == null && unit.getMem() == null && unit.getStorage() == null) {
        jobs.add(unit.getId());
      }
    }
    return jobs;
  }

  private static boolean isDeleted(Device device) {
    if (Boolean.TRUE.equals(device.getIsDeleted())) {
      return true;
    }
    String name = device.getName();
    return name != null && name.contains("_deleted_");
  }

  private static String nameOf(Device device) {
    String name = device.getName();
    return (name == null || name.isBlank()) ? "(이름 없음)" : name;
  }
}
