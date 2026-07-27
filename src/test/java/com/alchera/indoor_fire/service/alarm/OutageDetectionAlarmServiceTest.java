package com.alchera.indoor_fire.service.alarm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.service.alarm.OutageDetectionAlarmService.AlarmAction;
import com.alchera.indoor_fire.service.alarm.OutageDetectionAlarmService.AlarmState;

/**
 * 장애 탐지 알람의 순수 판정·상태 전이 로직 검증(FSIF-1456).
 * HTTP/Slack I/O 없이 static 메서드만 대상으로 한다(PrometheusClientTest 와 동일한 관례).
 */
@DisplayName("OutageDetectionAlarmService — 임계 판정·상태 전이(FSIF-1456)")
class OutageDetectionAlarmServiceTest {

  private final LocalDateTime t0 = LocalDateTime.of(2026, 7, 14, 10, 0, 0);
  private final Duration cooldown = Duration.ofMinutes(30);

  @Nested
  @DisplayName("Tomcat 포화 임계 판정")
  class TomcatSaturation {

    @Test
    @DisplayName("지속 비율이 임계 초과면 발화 대상이다")
    void aboveThreshold() {
      assertThat(OutageDetectionAlarmService.tomcatSaturated(0.85, 0.8)).isTrue();
    }

    @Test
    @DisplayName("임계 이하면 정상(false)이다")
    void belowThreshold() {
      assertThat(OutageDetectionAlarmService.tomcatSaturated(0.80, 0.8)).isFalse();
      assertThat(OutageDetectionAlarmService.tomcatSaturated(0.5, 0.8)).isFalse();
    }

    @Test
    @DisplayName("값이 없으면(조회 실패) 정상(false)이 아니라 미평가(null)로 구분한다")
    void nullIsUnevaluated() {
      assertThat(OutageDetectionAlarmService.tomcatSaturated(null, 0.8)).isNull();
    }
  }

  @Nested
  @DisplayName("처리량 급락 판정")
  class ThroughputDrop {

    // 기준선 100/분 = 1.667/초, 하한 30/분 = 0.5/초, dropRatio 0.3
    private final double base = 100.0 / 60.0;
    private final double minBaselinePerSec = 30.0 / 60.0;

    @Test
    @DisplayName("현재 처리량이 기준선의 30% 미만이면 급락으로 본다")
    void dropsBelowRatio() {
      double current = base * 0.2; // 20% 수준
      assertThat(OutageDetectionAlarmService.throughputDropped(current, base, 0.3, minBaselinePerSec))
          .isTrue();
    }

    @Test
    @DisplayName("현재 처리량이 임계 비율 이상이면 정상이다")
    void staysAboveRatio() {
      double current = base * 0.5;
      assertThat(OutageDetectionAlarmService.throughputDropped(current, base, 0.3, minBaselinePerSec))
          .isFalse();
    }

    @Test
    @DisplayName("기준선이 최소 트래픽 하한 미만이면(야간 등) 급락이어도 미평가(null)로 보류한다")
    void skipsWhenBaselineTooLow() {
      double lowBase = 10.0 / 60.0; // 10/분 < 30/분 하한
      assertThat(OutageDetectionAlarmService.throughputDropped(0.0, lowBase, 0.3, minBaselinePerSec))
          .isNull();
    }

    @Test
    @DisplayName("현재/기준선 값이 없으면(데이터 없음/신규 지표) 정상이 아니라 미평가(null)로 구분한다")
    void nullValuesAreUnevaluated() {
      assertThat(OutageDetectionAlarmService.throughputDropped(null, base, 0.3, minBaselinePerSec))
          .isNull();
      assertThat(OutageDetectionAlarmService.throughputDropped(0.1, null, 0.3, minBaselinePerSec))
          .isNull();
    }
  }

  @Nested
  @DisplayName("발화/복구/재발화 상태 전이")
  class StateMachine {

    @Test
    @DisplayName("연속 임계 도달 횟수가 요구치에 이르면 최초 발화한다")
    void firesAfterRequiredConsecutive() {
      AlarmState s = new AlarmState();
      assertThat(OutageDetectionAlarmService.decide(s, true, 3, cooldown, t0)).isEqualTo(AlarmAction.NONE);
      assertThat(OutageDetectionAlarmService.decide(s, true, 3, cooldown, t0.plusMinutes(1)))
          .isEqualTo(AlarmAction.NONE);
      assertThat(OutageDetectionAlarmService.decide(s, true, 3, cooldown, t0.plusMinutes(2)))
          .isEqualTo(AlarmAction.FIRE);
      assertThat(s.active).isTrue();
    }

    @Test
    @DisplayName("required=1 이면 즉시 발화한다")
    void firesImmediatelyWhenRequiredOne() {
      AlarmState s = new AlarmState();
      assertThat(OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0)).isEqualTo(AlarmAction.FIRE);
    }

    @Test
    @DisplayName("발화 중에는 쿨다운이 지나기 전엔 재발화하지 않고, 지나면 재발화한다")
    void refiresOnlyAfterCooldown() {
      AlarmState s = new AlarmState();
      OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0); // FIRE @ t0

      assertThat(OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0.plusMinutes(10)))
          .isEqualTo(AlarmAction.NONE); // 쿨다운(30분) 미경과
      assertThat(OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0.plusMinutes(30)))
          .isEqualTo(AlarmAction.REFIRE); // 30분 경과 → 재발화
    }

    @Test
    @DisplayName("발화 중 조건이 해소되면 복구 알림을 내고 상태를 초기화한다")
    void recoversWhenConditionClears() {
      AlarmState s = new AlarmState();
      OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0); // FIRE

      assertThat(OutageDetectionAlarmService.decide(s, false, 1, cooldown, t0.plusMinutes(5)))
          .isEqualTo(AlarmAction.RECOVER);
      assertThat(s.active).isFalse();
      assertThat(s.consecutiveBreaches).isZero();
    }

    @Test
    @DisplayName("발화한 적 없이 조건이 해소되면 아무 동작도 하지 않는다")
    void noRecoverWhenNeverFired() {
      AlarmState s = new AlarmState();
      assertThat(OutageDetectionAlarmService.decide(s, false, 1, cooldown, t0))
          .isEqualTo(AlarmAction.NONE);
    }

    @Test
    @DisplayName("발화 중 조회 실패(null)면 거짓 복구하지 않고 상태를 그대로 유지한다")
    void holdsStateWhenUnevaluatedWhileActive() {
      AlarmState s = new AlarmState();
      OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0); // FIRE @ t0

      // 폴링 1회 실패(null) — 복구/리셋되면 안 된다.
      assertThat(OutageDetectionAlarmService.decide(s, null, 1, cooldown, t0.plusMinutes(1)))
          .isEqualTo(AlarmAction.NONE);
      assertThat(s.active).isTrue();
      assertThat(s.lastFiredAt).isEqualTo(t0); // 쿨다운 기준점도 보존

      // 쿨다운(30분) 미경과 구간에선 여전히 재발화하지 않는다(쿨다운 무력화 방지).
      assertThat(OutageDetectionAlarmService.decide(s, true, 1, cooldown, t0.plusMinutes(10)))
          .isEqualTo(AlarmAction.NONE);
    }

    @Test
    @DisplayName("발화한 적 없이 미평가(null)만 이어지면 발화하지 않는다")
    void neverFiresWhileOnlyUnevaluated() {
      AlarmState s = new AlarmState();
      assertThat(OutageDetectionAlarmService.decide(s, null, 1, cooldown, t0))
          .isEqualTo(AlarmAction.NONE);
      assertThat(s.active).isFalse();
      assertThat(s.consecutiveBreaches).isZero();
    }

    @Test
    @DisplayName("연속 확인 도중 미평가(null)가 끼어도 카운트가 리셋되지 않는다")
    void unevaluatedDoesNotResetConsecutive() {
      AlarmState s = new AlarmState();
      OutageDetectionAlarmService.decide(s, true, 2, cooldown, t0); // 1회
      OutageDetectionAlarmService.decide(s, null, 2, cooldown, t0.plusMinutes(1)); // 미평가 — 유지
      assertThat(OutageDetectionAlarmService.decide(s, true, 2, cooldown, t0.plusMinutes(2)))
          .isEqualTo(AlarmAction.FIRE); // 2회째 → 발화
    }

    @Test
    @DisplayName("발화 직전 중간에 조건이 끊기면 연속 카운트가 리셋되어 재차 요구치를 채워야 발화한다")
    void resetsConsecutiveOnGap() {
      AlarmState s = new AlarmState();
      OutageDetectionAlarmService.decide(s, true, 2, cooldown, t0);
      OutageDetectionAlarmService.decide(s, false, 2, cooldown, t0.plusMinutes(1)); // 리셋
      assertThat(OutageDetectionAlarmService.decide(s, true, 2, cooldown, t0.plusMinutes(2)))
          .isEqualTo(AlarmAction.NONE);
      assertThat(OutageDetectionAlarmService.decide(s, true, 2, cooldown, t0.plusMinutes(3)))
          .isEqualTo(AlarmAction.FIRE);
    }
  }

  @Nested
  @DisplayName("PromQL 생성")
  class PromQlBuilders {

    @Test
    @DisplayName("Tomcat 지속 포화 쿼리는 min_over_time 서브쿼리로 지속성을, max 로 최악 노드를 인코딩한다")
    void tomcatPromQL() {
      String q = OutageDetectionAlarmService.tomcatSaturationPromQL(5);
      assertThat(q).isEqualTo(
          "max(min_over_time((tomcat_threads_busy_threads / tomcat_threads_config_max_threads)[5m:30s]))");
    }

    @Test
    @DisplayName("처리량 현재/기준선 쿼리는 event_request_total rate 를 전 노드 합산하고 기준선은 offset 을 건다")
    void throughputPromQL() {
      assertThat(OutageDetectionAlarmService.throughputCurrentPromQL(5))
          .isEqualTo("sum(rate(event_request_total[5m]))");
      assertThat(OutageDetectionAlarmService.throughputBaselinePromQL(5, "1w"))
          .isEqualTo("sum(rate(event_request_total[5m] offset 1w))");
    }
  }
}
