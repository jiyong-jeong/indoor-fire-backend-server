package com.alchera.indoor_fire.util.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("KstTime — UTC↔KST 변환 유틸 (FSIF-1462)")
class KstTimeTest {

  private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");

  @Test
  @DisplayName("toKst 는 UTC 저장값에 9시간을 더한 KST 벽시계 시각을 반환한다")
  void toKstAddsNineHours() {
    LocalDateTime utc = LocalDateTime.of(2026, 7, 2, 15, 30, 0);
    assertThat(KstTime.toKst(utc)).isEqualTo(LocalDateTime.of(2026, 7, 3, 0, 30, 0));
  }

  @Test
  @DisplayName("toUtc 는 KST 벽시계 시각에서 9시간을 뺀 UTC 값을 반환한다")
  void toUtcSubtractsNineHours() {
    LocalDateTime kst = LocalDateTime.of(2026, 7, 3, 0, 30, 0);
    assertThat(KstTime.toUtc(kst)).isEqualTo(LocalDateTime.of(2026, 7, 2, 15, 30, 0));
  }

  @Test
  @DisplayName("formatKst 는 UTC 값을 KST 로 변환해 포맷팅한다")
  void formatKstConverts() {
    LocalDateTime utc = LocalDateTime.of(2026, 7, 2, 23, 0, 0);
    assertThat(KstTime.formatKst(utc, FORMAT)).isEqualTo("2026.07.03 08:00");
  }

  @Test
  @DisplayName("null 입력은 null 로 안전하게 처리한다")
  void nullSafe() {
    assertThat(KstTime.toKst(null)).isNull();
    assertThat(KstTime.toUtc(null)).isNull();
    assertThat(KstTime.formatKst(null, FORMAT)).isNull();
  }

  @Test
  @DisplayName("KST 하루 경계는 전날 15:00 ~ 당일 14:59:59 UTC 로 환산된다")
  void dayBoundaryToUtc() {
    LocalDate date = LocalDate.of(2026, 7, 3);
    assertThat(KstTime.kstStartOfDayToUtc(date)).isEqualTo(LocalDateTime.of(2026, 7, 2, 15, 0, 0));
    assertThat(KstTime.kstEndOfDayToUtc(date)).isEqualTo(LocalDateTime.of(2026, 7, 3, 14, 59, 59));
  }
}
