package com.alchera.indoor_fire.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto.HwUnit;

class ReportStatusCalculatorTest {

  @Nested
  @DisplayName("HW 리소스 상태 임계값")
  class HwStatusThresholds {

    @Test
    @DisplayName("CPU 69 → normal, 70 → caution (경계 ≥)")
    void cpu_70_isCaution() {
      assertThat(ReportStatusCalculator.resolveHwStatus(69.99, 0.0, 0.0)).isEqualTo("normal");
      assertThat(ReportStatusCalculator.resolveHwStatus(70.0, 0.0, 0.0)).isEqualTo("caution");
    }

    @Test
    @DisplayName("CPU 80 → caution, 80 초과 → warning (경계 >)")
    void cpu_above80_isWarning() {
      assertThat(ReportStatusCalculator.resolveHwStatus(80.0, 0.0, 0.0)).isEqualTo("caution");
      assertThat(ReportStatusCalculator.resolveHwStatus(80.001, 0.0, 0.0)).isEqualTo("warning");
    }

    @Test
    @DisplayName("Memory 70 → caution, 85 → caution, 86 → warning")
    void memory_thresholds() {
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 69.99, 0.0)).isEqualTo("normal");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 70.0, 0.0)).isEqualTo("caution");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 85.0, 0.0)).isEqualTo("caution");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 85.001, 0.0)).isEqualTo("warning");
    }

    @Test
    @DisplayName("Storage 70 → caution, 85 → caution, 86 → warning")
    void storage_thresholds() {
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 0.0, 69.99)).isEqualTo("normal");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 0.0, 70.0)).isEqualTo("caution");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 0.0, 85.0)).isEqualTo("caution");
      assertThat(ReportStatusCalculator.resolveHwStatus(0.0, 0.0, 85.001)).isEqualTo("warning");
    }

    @Test
    @DisplayName("리소스 중 가장 높은 등급 채택 (worst-case wins)")
    void worstCase_wins() {
      // CPU normal, memory warning → warning
      assertThat(ReportStatusCalculator.resolveHwStatus(10.0, 90.0, 10.0)).isEqualTo("warning");
      // CPU caution, memory normal → caution
      assertThat(ReportStatusCalculator.resolveHwStatus(75.0, 10.0, 10.0)).isEqualTo("caution");
      // 모두 normal
      assertThat(ReportStatusCalculator.resolveHwStatus(10.0, 10.0, 10.0)).isEqualTo("normal");
    }

    @Test
    @DisplayName("null 값은 normal 로 취급")
    void null_isNormal() {
      assertThat(ReportStatusCalculator.resolveHwStatus(null, null, null)).isEqualTo("normal");
    }
  }

  @Nested
  @DisplayName("리포트 종합 상태")
  class OverallStatus {

    @Test
    @DisplayName("HW 모두 normal + selfAction=0 → NORMAL")
    void allNormal_returnsNormal() {
      List<HwUnit> hw = List.of(hw("normal"), hw("normal"));
      assertThat(ReportStatusCalculator.calculateOverall(hw, 0L)).isEqualTo(ReportOverallStatus.NORMAL);
    }

    @Test
    @DisplayName("HW 1대 caution + selfAction=0 → CAUTION (조건 A)")
    void oneCaution_returnsCaution() {
      List<HwUnit> hw = List.of(hw("normal"), hw("caution"));
      assertThat(ReportStatusCalculator.calculateOverall(hw, 0L)).isEqualTo(ReportOverallStatus.CAUTION);
    }

    @Test
    @DisplayName("HW 1대 warning → WARNING (selfAction 무관)")
    void anyWarning_returnsWarning() {
      List<HwUnit> hw = List.of(hw("warning"), hw("normal"));
      assertThat(ReportStatusCalculator.calculateOverall(hw, 0L)).isEqualTo(ReportOverallStatus.WARNING);
      assertThat(ReportStatusCalculator.calculateOverall(hw, 100L)).isEqualTo(ReportOverallStatus.WARNING);
    }

    @Test
    @DisplayName("HW 모두 normal + selfAction>0 → CAUTION (조건 B)")
    void selfActionPositive_returnsCaution() {
      List<HwUnit> hw = List.of(hw("normal"));
      assertThat(ReportStatusCalculator.calculateOverall(hw, 1L)).isEqualTo(ReportOverallStatus.CAUTION);
    }

    @Test
    @DisplayName("warning + caution 혼합 → WARNING (worst wins)")
    void warningPlusCaution_returnsWarning() {
      List<HwUnit> hw = List.of(hw("caution"), hw("warning"));
      assertThat(ReportStatusCalculator.calculateOverall(hw, 0L)).isEqualTo(ReportOverallStatus.WARNING);
    }

    @Test
    @DisplayName("HW 비어 있음 + selfAction=0 → NORMAL")
    void empty_returnsNormal() {
      assertThat(ReportStatusCalculator.calculateOverall(List.of(), 0L)).isEqualTo(ReportOverallStatus.NORMAL);
      assertThat(ReportStatusCalculator.calculateOverall(null, 0L)).isEqualTo(ReportOverallStatus.NORMAL);
    }

    @Test
    @DisplayName("HW 비어 있음 + selfAction>0 → CAUTION")
    void empty_butSelfAction_returnsCaution() {
      assertThat(ReportStatusCalculator.calculateOverall(List.of(), 5L)).isEqualTo(ReportOverallStatus.CAUTION);
    }
  }

  private HwUnit hw(String status) {
    return HwUnit.builder().id("test-job").status(status).build();
  }
}
