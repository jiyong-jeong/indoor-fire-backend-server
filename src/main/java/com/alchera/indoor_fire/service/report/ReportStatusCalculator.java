package com.alchera.indoor_fire.service.report;

import java.util.List;

import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;

/**
 * HW 리소스 상태 / 리포트 종합 상태 계산 헬퍼.
 *
 * HW 리소스 상태 임계값 (CPU / Memory / Storage)
 *   - WARNING: CPU > 80%, Memory > 85%, Storage > 85%
 *   - CAUTION: CPU >= 70% (~80%), Memory >= 70% (~85%), Storage >= 70% (~85%)
 *   - NORMAL : 그 외
 * 한 기기의 상태 = CPU/Memory/Storage 중 가장 높은 등급.
 *
 * 리포트 종합 상태
 *   - WARNING: HW 기기 중 1대 이상이 WARNING
 *   - CAUTION: WARNING 아닌 상태에서 (HW 기기 중 1대 이상이 CAUTION) 또는 (selfActionCount > 0)
 *   - NORMAL : 위 둘 모두 해당 없음
 */
public final class ReportStatusCalculator {

  static final String HW_NORMAL = "normal";
  static final String HW_CAUTION = "caution";
  static final String HW_WARNING = "warning";

  private ReportStatusCalculator() {}

  public static String resolveHwStatus(Double cpu, Double mem, Double storage) {
    if (greaterThan(cpu, 80) || greaterThan(mem, 85) || greaterThan(storage, 85)) {
      return HW_WARNING;
    }
    if (greaterOrEqual(cpu, 70) || greaterOrEqual(mem, 70) || greaterOrEqual(storage, 70)) {
      return HW_CAUTION;
    }
    return HW_NORMAL;
  }

  public static ReportOverallStatus calculateOverall(List<HwUnit> hwUnits, long selfActionCount) {
    boolean anyWarning = false;
    boolean anyCaution = false;
    if (hwUnits != null) {
      for (HwUnit unit : hwUnits) {
        if (unit == null) continue;
        if (HW_WARNING.equalsIgnoreCase(unit.getStatus())) {
          anyWarning = true;
          break;
        }
        if (HW_CAUTION.equalsIgnoreCase(unit.getStatus())) {
          anyCaution = true;
        }
      }
    }
    if (anyWarning) {
      return ReportOverallStatus.WARNING;
    }
    if (anyCaution || selfActionCount > 0) {
      return ReportOverallStatus.CAUTION;
    }
    return ReportOverallStatus.NORMAL;
  }

  private static boolean greaterThan(Double value, double threshold) {
    return value != null && value > threshold;
  }

  private static boolean greaterOrEqual(Double value, double threshold) {
    return value != null && value >= threshold;
  }
}
