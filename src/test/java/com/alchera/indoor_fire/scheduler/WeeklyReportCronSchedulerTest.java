package com.alchera.indoor_fire.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("WeeklyReportCronScheduler — 발송일 기준 직전 7일(지난 금~목) 기간 산정")
class WeeklyReportCronSchedulerTest {

  private final LocalDate runFriday = LocalDate.of(2026, 7, 3); // 금요일

  @Test
  @DisplayName("시작일은 지난 금요일(발송일 -7일)")
  void startDate_isPreviousFriday() {
    LocalDate start = WeeklyReportCronScheduler.startDateFor(runFriday);

    assertThat(start).isEqualTo(LocalDate.of(2026, 6, 26));
    assertThat(start.getDayOfWeek()).isEqualTo(DayOfWeek.FRIDAY);
  }

  @Test
  @DisplayName("종료일은 어제 목요일(발송일 -1일)")
  void endDate_isYesterdayThursday() {
    LocalDate end = WeeklyReportCronScheduler.endDateFor(runFriday);

    assertThat(end).isEqualTo(LocalDate.of(2026, 7, 2));
    assertThat(end.getDayOfWeek()).isEqualTo(DayOfWeek.THURSDAY);
  }

  @Test
  @DisplayName("기간은 발송일을 제외한 정확히 7일(양끝 포함)")
  void period_isExactlySevenInclusiveDays() {
    LocalDate start = WeeklyReportCronScheduler.startDateFor(runFriday);
    LocalDate end = WeeklyReportCronScheduler.endDateFor(runFriday);

    assertThat(ChronoUnit.DAYS.between(start, end)).isEqualTo(6); // 양끝 포함 시 7일
    assertThat(end).isBefore(runFriday);
  }
}
