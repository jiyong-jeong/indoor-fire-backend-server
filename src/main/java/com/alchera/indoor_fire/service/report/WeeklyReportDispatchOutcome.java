package com.alchera.indoor_fire.service.report;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;

import lombok.Getter;

/**
 * 주간 리포트 1개 고객사 발송 결과를 발송 결과 노티(FSIF-1437)용으로 분류한 값.
 *
 * 분류 우선순위:
 *  1. 수신자 없음(이메일 SKIPPED) → 미송신 대상(NOT_SENT)
 *  2. 이메일 발송 실패(FAILED) → 송신 실패(SEND_FAILURE)
 *  3. 직전 7일 하드웨어 리소스를 하나도 수집하지 못한 device 가 하나라도 존재
 *     → 발송됨·데이터 미수집(SENT_DATA_INCOMPLETE, "데이터 미수집")
 *  4. 그 외 → 발송 성공(SUCCESS)
 *
 * 3번은 이메일이 정상 발송된(status ≠ FAILED/SKIPPED) 뒤에만 도달하므로 발송 실패가 아니다.
 * 이메일은 나갔고 하드웨어 지표만 비었다는 뜻이라, 발송 성공 집계에 포함하되 "데이터 미수집"으로 별도 표기한다(FSIF-1450).
 *
 * 데모 모드는 주간 리포트 발송 대상에서 제외되지 않는다. 데모 모드는 시연용 임시 모드로 이 기능과 무관하며,
 * 리포트는 정상 발송되므로 일반 고객사와 동일하게 발송 결과로 분류한다(FSIF-1437 리뷰 반영).
 *
 * prometheusJob 미설정(null 또는 빈 문자열 — {@link Device#hasPrometheusJob()}) device 는 판정 대상에서 제외한다.
 * 모니터링 device 가 전무한 고객사는 스케줄러가 고객사 단위 '판정 제외'({@code SKIPPED_UNASSIGNED})로 집계한다
 * (2026-07-14 피드백 재분류). 발송된 고객사의 device 단위 미설정 정보는 더 이상 노티에 노출하지 않는다.
 *
 * 삭제된 device(is_deleted 플래그 또는 소프트삭제 rename 마커 "_deleted_")는 모든 노티 목록에서 제외한다.
 * 스케줄러가 is_deleted=false 로 조회해도 legacy 데이터에서 플래그가 누락된 채 이름만 rename 된 사례가 남아 있어
 * 이름 마커로 한 번 더 방어한다(FSIF-1437 후속 — 담당자 답변 1).
 */
@Getter
public class WeeklyReportDispatchOutcome {

  public enum Category {
    SUCCESS,               // 발송 성공
    SENT_DATA_INCOMPLETE,  // 발송됨 · 부분 데이터 미수집 (이메일은 정상 발송, 일부 device 지표만 비어있음)
    SEND_FAILURE,          // 이메일 발송 실패
    NOT_SENT,              // 미발송 (수신자 없음)
    SKIPPED_NO_DATA,       // 데이터 미수집(job 있으나 무데이터)으로 발송 제외 (이메일 미발송, FSIF-1464)
    SKIPPED_UNASSIGNED     // 판정 제외(prometheusJob 미설정 — 모니터링 device 전무)로 발송 제외 (이메일 미발송, FSIF-1464)
  }

  private final String clientName;
  private final Category category;
  private final String reason;
  private final List<String> undetectedDevices;   // 데이터 미수집 device 명 (SENT_DATA_INCOMPLETE)

  private WeeklyReportDispatchOutcome(String clientName, Category category, String reason,
                                      List<String> undetectedDevices) {
    this.clientName = clientName;
    this.category = category;
    this.reason = reason;
    this.undetectedDevices = undetectedDevices;
  }

  public static WeeklyReportDispatchOutcome classify(Client client, List<Device> devices,
                                              WeeklyReportDto reportDto, WeeklyReportSendResult result) {
    Map<String, String> jobToName = new LinkedHashMap<>();
    Set<String> deletedJobs = new HashSet<>();
    if (devices != null) {
      for (Device device : devices) {
        if (isDeleted(device)) {
          // 삭제된 device 는 노티 대상에서 제외. 다만 job 이 리포트 hwUnits 에 null 지표로 남아 있으면
          // 미수집 집계에서 raw job ID 로 새어나갈 수 있어, job 을 명시적으로 제외 대상에 등록한다.
          if (device.hasPrometheusJob()) {
            deletedJobs.add(device.getPrometheusJob());
          }
          continue;
        }
        if (device.hasPrometheusJob()) {
          jobToName.putIfAbsent(device.getPrometheusJob(), nameOf(device));
        }
      }
    }

    List<String> undetected = collectUndetected(reportDto, jobToName, deletedJobs);

    Category category;
    String reason;
    if (result != null && result.getStatus() == ReportSendStatus.SKIPPED) {
      category = Category.NOT_SENT;
      reason = "수신자 없음";
    } else if (result != null && result.getStatus() == ReportSendStatus.FAILED) {
      category = Category.SEND_FAILURE;
      // 원문 SMTP 에러는 히스토리/로그에만 남기고, Slack 노티에는 한글 사유만 노출한다(담당자 답변 3-a).
      reason = WeeklyReportEmailErrorClassifier.toKoreanReason(result.getErrorMessage());
    } else if (!undetected.isEmpty()) {
      category = Category.SENT_DATA_INCOMPLETE;
      reason = "데이터 미수집";
    } else {
      category = Category.SUCCESS;
      reason = null;
    }

    return new WeeklyReportDispatchOutcome(clientLabel(client), category, reason, undetected);
  }

  /**
   * FSIF-1464: 데이터 미수집으로 리포트 이메일을 아예 발송하지 않은 고객사.
   * 발송하지 않았으므로 발송 성공/실패 어디에도 속하지 않으며, 운영자 디버깅을 위해 미수집 device 명단과 함께 노티에 별도 표기한다(담당자 답변 6).
   */
  public static WeeklyReportDispatchOutcome skippedNoData(Client client, List<String> noDataDevices) {
    return new WeeklyReportDispatchOutcome(
        clientLabel(client),
        Category.SKIPPED_NO_DATA,
        "데이터 미수집(미발송)",
        noDataDevices != null ? noDataDevices : List.of());
  }

  /**
   * FSIF-1464(2026-07-14 피드백): '판정 제외' — 모니터링 대상(prometheusJob) device 가 하나도 없어 HW 섹션이 항상
   * empty view 로 나가는 고객사. 데이터 미수집(job 있으나 무데이터)과 별도 버킷으로 집계한다. 이메일은 발송하지 않으며,
   * 운영자 디버깅을 위해 해당 device 명단과 함께 노티에 별도 표기한다.
   */
  public static WeeklyReportDispatchOutcome skippedUnassigned(Client client, List<String> devices) {
    return new WeeklyReportDispatchOutcome(
        clientLabel(client),
        Category.SKIPPED_UNASSIGNED,
        "판정 제외(prometheusJob 미설정)",
        devices != null ? devices : List.of());
  }

  /**
   * 리포트 생성/발송 도중 예외로 처리하지 못한 고객사 — 송신 실패로 집계한다.
   * 원문 예외 메시지는 스케줄러 로그에 남기고, Slack 노티에는 한글 사유만 노출한다(담당자 답변 3-a).
   */
  public static WeeklyReportDispatchOutcome error(Client client, String message) {
    return new WeeklyReportDispatchOutcome(
        clientLabel(client),
        Category.SEND_FAILURE,
        "처리 오류(기타)",
        List.of());
  }

  /** 삭제된 device 판별 — is_deleted 플래그 또는 소프트삭제 rename 마커("_deleted_") 중 하나라도 해당. */
  private static boolean isDeleted(Device device) {
    if (Boolean.TRUE.equals(device.getIsDeleted())) {
      return true;
    }
    String name = device.getName();
    return name != null && name.contains("_deleted_");
  }

  private static List<String> collectUndetected(WeeklyReportDto reportDto, Map<String, String> jobToName,
                                                Set<String> deletedJobs) {
    List<String> undetected = new ArrayList<>();
    if (reportDto == null || reportDto.getHwUnits() == null) {
      return undetected;
    }
    for (HwUnit unit : reportDto.getHwUnits()) {
      if (deletedJobs.contains(unit.getId())) {
        continue;   // 삭제된 device 의 job 은 미수집 목록에서 제외(raw job ID 노출 방지)
      }
      // 직전 7일 CPU/메모리/스토리지를 하나도 수집하지 못함 = Prometheus 쿼리 결과 없음(null)
      if (unit.getCpu() == null && unit.getMem() == null && unit.getStorage() == null) {
        undetected.add(jobToName.getOrDefault(unit.getId(), unit.getId()));
      }
    }
    return undetected;
  }

  private static String clientLabel(Client client) {
    String description = client.getDescription();
    if (description != null && !description.isBlank()) {
      return description;
    }
    return blankToDefault(client.getName(), "(이름 없음)");
  }

  private static String nameOf(Device device) {
    return blankToDefault(device.getName(), "(이름 없음)");
  }

  private static String blankToDefault(String value, String fallback) {
    return (value == null || value.isBlank()) ? fallback : value;
  }
}
