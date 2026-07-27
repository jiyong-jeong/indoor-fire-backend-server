package com.alchera.indoor_fire.service.alarm;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.service.report.PrometheusClient;
import com.alchera.indoor_fire.service.slack.SlackService;

import lombok.extern.slf4j.Slf4j;

/**
 * 장애 탐지 알람 서비스 (FSIF-1456) — FSIF-1409 권고 3 후속.
 *
 * 담당자(Matthew Jeong) 답변 반영:
 *  - 기존 패턴(PromQL 폴링 → Slack, @Scheduled)으로 백엔드에서 직접 구현.
 *  - ① Tomcat busy 스레드 포화: tomcat_threads_busy_threads / tomcat_threads_config_max_threads 가
 *    임계(기본 80%)를 지속(기본 5분) 초과하면 발화.
 *  - ② 처리량 급락: rate(event_request_total) 가 "지난주 동시간(계절성 기준선)" 대비 급락하면 발화.
 *    야간 저트래픽 오탐 방지를 위해 기준선이 최소 트래픽 하한 미만이면 판정을 보류한다.
 *  - ③ ELB 5XX 는 CloudWatch 소관이라 DevOps 로 이관(docs/outage-detection-alarms.md 가이드).
 *  - 재발화 쿨다운/스로틀 + 복구(recovery) 알림 포함. (기존 notification_throttle 테이블은 롤백되어
 *    남아있지 않으므로 노드 로컬 in-memory 상태 머신으로 구현.)
 *
 * 판정·상태 전이 로직은 순수 static 메서드로 분리해 단위 테스트로 검증한다
 * (PrometheusClient.toTargetHealth 와 동일한 관례).
 */
@Service
@Slf4j
public class OutageDetectionAlarmService {

  private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  private final PrometheusClient prometheusClient;
  private final SlackService slackService;

  @Value("${alarm.outage.tomcat.busy-threshold:0.8}")
  private double tomcatBusyThreshold;

  @Value("${alarm.outage.tomcat.sustain-minutes:5}")
  private int tomcatSustainMinutes;

  @Value("${alarm.outage.tomcat.required-consecutive:1}")
  private int tomcatRequiredConsecutive;

  @Value("${alarm.outage.throughput.window-minutes:5}")
  private int throughputWindowMinutes;

  @Value("${alarm.outage.throughput.baseline-offset:1w}")
  private String throughputBaselineOffset;

  @Value("${alarm.outage.throughput.drop-ratio:0.3}")
  private double throughputDropRatio;

  @Value("${alarm.outage.throughput.min-baseline-per-min:30}")
  private double throughputMinBaselinePerMin;

  @Value("${alarm.outage.throughput.required-consecutive:3}")
  private int throughputRequiredConsecutive;

  @Value("${alarm.outage.cooldown-minutes:30}")
  private int cooldownMinutes;

  // 노드 로컬 알람 상태 (스케줄러 스레드에서 단일 진입).
  private final AlarmState tomcatState = new AlarmState();
  private final AlarmState throughputState = new AlarmState();

  public OutageDetectionAlarmService(PrometheusClient prometheusClient, SlackService slackService) {
    this.prometheusClient = prometheusClient;
    this.slackService = slackService;
  }

  /** 스케줄러가 폴링 주기마다 호출. 3종(구현 대상 2종) 알람을 평가하고 필요 시 Slack 발송. */
  public void evaluateAll() {
    evaluateTomcatSaturation();
    evaluateThroughputDrop();
  }

  // ── ① Tomcat busy 스레드 포화 ──────────────────────────────────────────────
  void evaluateTomcatSaturation() {
    Duration cooldown = Duration.ofMinutes(cooldownMinutes);
    Double sustainedRatio = prometheusClient.query(tomcatSaturationPromQL(tomcatSustainMinutes));
    Boolean breach = tomcatSaturated(sustainedRatio, tomcatBusyThreshold);

    LocalDateTime now = LocalDateTime.now();
    AlarmAction action = decide(tomcatState, breach, tomcatRequiredConsecutive, cooldown, now);
    if (action == AlarmAction.NONE) {
      return;
    }

    String pct = sustainedRatio != null ? String.format("%.1f%%", sustainedRatio * 100) : "N/A";
    String thresholdPct = String.format("%.0f%%", tomcatBusyThreshold * 100);
    if (action == AlarmAction.RECOVER) {
      send(recoveryMessage("Tomcat 스레드풀 포화 해소",
          String.format("busy/max 비율이 임계(%s) 아래로 회복했습니다. (현재 %s)", thresholdPct, pct), now));
    } else {
      send(firingMessage(action, "🔥 Tomcat 스레드풀 포화",
          String.format("busy 스레드 비율이 최근 %d분 연속 임계 %s 를 초과했습니다. (현재 %s)\n"
              + "→ 연결 수용/처리 지연 위험. 스레드풀·업스트림 의존성을 즉시 점검하세요.",
              tomcatSustainMinutes, thresholdPct, pct), now));
    }
  }

  // ── ② 처리량(event_request_total) 급락 ────────────────────────────────────
  void evaluateThroughputDrop() {
    Duration cooldown = Duration.ofMinutes(cooldownMinutes);
    Double current = prometheusClient.query(throughputCurrentPromQL(throughputWindowMinutes));
    Double baseline = prometheusClient.query(
        throughputBaselinePromQL(throughputWindowMinutes, throughputBaselineOffset));
    double minBaselinePerSec = throughputMinBaselinePerMin / 60.0;
    Boolean breach = throughputDropped(current, baseline, throughputDropRatio, minBaselinePerSec);

    LocalDateTime now = LocalDateTime.now();
    AlarmAction action = decide(throughputState, breach, throughputRequiredConsecutive, cooldown, now);
    if (action == AlarmAction.NONE) {
      return;
    }

    String curMin = current != null ? String.format("%.1f", current * 60) : "N/A";
    String baseMin = baseline != null ? String.format("%.1f", baseline * 60) : "N/A";
    if (action == AlarmAction.RECOVER) {
      send(recoveryMessage("이벤트 처리량 회복",
          String.format("처리량이 정상 범위로 회복했습니다. (현재 %s/분, 기준 %s/분)", curMin, baseMin), now));
    } else {
      send(firingMessage(action, "📉 이벤트 처리량 급락",
          String.format("[EVENT_REQUEST] 처리량이 지난주 동시간 대비 %.0f%% 미만으로 급락했습니다.\n"
              + "현재 %s/분 · 기준(지난주 동시간) %s/분.\n"
              + "→ 업스트림(AI Box) 요청 중단 또는 수신 경로 장애 가능성. 즉시 확인하세요.",
              throughputDropRatio * 100, curMin, baseMin), now));
    }
  }

  private void send(String message) {
    try {
      slackService.sendMessage(message, false);
    } catch (Exception e) {
      // Slack 발송 실패가 스케줄러를 죽이지 않도록 삼킨다(fail-open).
      log.error("장애 탐지 알람 Slack 발송 실패: {}", e.getMessage(), e);
    }
  }

  private String firingMessage(AlarmAction action, String title, String body, LocalDateTime now) {
    String prefix = action == AlarmAction.REFIRE ? "[재발화] " : "";
    return String.format("%s*%s* [심각]\n%s\n⏰ %s", prefix, title, body, now.format(TS));
  }

  private String recoveryMessage(String title, String body, LocalDateTime now) {
    return String.format("✅ *%s* [복구]\n%s\n⏰ %s", title, body, now.format(TS));
  }

  // ── 순수 로직 (단위 테스트 대상) ──────────────────────────────────────────

  /**
   * 발화/복구/재발화 상태 전이 결정. state 를 변이시키고 취할 동작을 반환한다.
   *
   * breach 는 3-state:
   *  - true  = 조건 위반(발화 후보)
   *  - false = 조건 해소(정상)
   *  - null  = 미평가(조회 실패/데이터 없음/기준선 하한 미달) → 상태 전이 없이 현재 상태 유지.
   *
   * null 을 false 로 뭉개면 발화 중 폴링 1회 실패가 "정상 복구" 로 오인돼 거짓 복구 알림 +
   * 알람 플래핑 + 쿨다운 무력화가 발생한다. 따라서 null 은 반드시 "유지(hold)" 로 처리한다.
   */
  static AlarmAction decide(AlarmState state, Boolean breach, int requiredConsecutive,
      Duration cooldown, LocalDateTime now) {
    if (breach == null) {
      // 미평가 — 알 수 없음. 연속 카운트/발화 상태를 건드리지 않고 그대로 유지한다.
      return AlarmAction.NONE;
    }
    if (breach) {
      state.consecutiveBreaches++;
      if (!state.active) {
        if (state.consecutiveBreaches >= Math.max(1, requiredConsecutive)) {
          state.active = true;
          state.lastFiredAt = now;
          return AlarmAction.FIRE;
        }
        return AlarmAction.NONE;
      }
      // 이미 발화 중 — 쿨다운 경과 시에만 재발화(스로틀).
      if (state.lastFiredAt == null || !now.isBefore(state.lastFiredAt.plus(cooldown))) {
        state.lastFiredAt = now;
        return AlarmAction.REFIRE;
      }
      return AlarmAction.NONE;
    }
    // 조건 미충족 — 발화 중이었으면 복구 알림.
    boolean wasActive = state.active;
    state.consecutiveBreaches = 0;
    state.active = false;
    state.lastFiredAt = null;
    return wasActive ? AlarmAction.RECOVER : AlarmAction.NONE;
  }

  /**
   * busy/max 지속 비율이 임계 초과인지. 3-state 반환:
   *  - null  = 값 없음(조회 실패) → 미평가. 발화도 복구도 트리거하지 않고 현재 상태 유지.
   *  - true  = 임계 초과(발화 후보)
   *  - false = 임계 이하(정상)
   */
  static Boolean tomcatSaturated(Double sustainedBusyRatio, double threshold) {
    if (sustainedBusyRatio == null) {
      return null;
    }
    return sustainedBusyRatio > threshold;
  }

  /**
   * 처리량 급락 판정. current/baseline 은 초당 rate. 3-state 반환:
   *  - null  = 미평가 → 발화도 복구도 트리거하지 않고 현재 상태 유지.
   *      · current/baseline 값 없음(데이터 없음/신규 지표 → 오탐 방지)
   *      · 기준선이 최소 트래픽 하한 미만(야간 저트래픽 오탐 방지 → 보류)
   *  - true  = current < baseline * dropRatio (급락)
   *  - false = 정상 범위
   *
   * "보류(하한 미달)" 를 false 로 두면 발화 중 야간 진입 시 거짓 복구가 나가므로 null 로 취급한다.
   */
  static Boolean throughputDropped(Double current, Double baseline, double dropRatio,
      double minBaselinePerSec) {
    if (current == null || baseline == null) {
      return null;
    }
    if (baseline < minBaselinePerSec) {
      return null;
    }
    return current < baseline * dropRatio;
  }

  /**
   * "N분 지속" 을 PromQL 레벨에서 인코딩: 최근 N분 구간의 busy/max 비율 최소값이 임계를 넘으면
   * 그 구간 내내 임계를 초과했다는 뜻. 여러 노드는 max() 로 최악 노드를 대표값으로 집계한다.
   */
  static String tomcatSaturationPromQL(int sustainMinutes) {
    return String.format(
        "max(min_over_time((tomcat_threads_busy_threads / tomcat_threads_config_max_threads)[%dm:30s]))",
        sustainMinutes);
  }

  /** 현재 처리량(초당). 전 노드 합산. */
  static String throughputCurrentPromQL(int windowMinutes) {
    return String.format("sum(rate(event_request_total[%dm]))", windowMinutes);
  }

  /** 계절성 기준선: offset 만큼 과거(기본 지난주 동시간)의 처리량(초당). 전 노드 합산. */
  static String throughputBaselinePromQL(int windowMinutes, String offset) {
    return String.format("sum(rate(event_request_total[%dm] offset %s))", windowMinutes, offset);
  }

  /** 노드 로컬 알람 상태. */
  static class AlarmState {
    int consecutiveBreaches;
    boolean active;
    LocalDateTime lastFiredAt;
  }

  enum AlarmAction {
    /** 아무 동작 없음. */
    NONE,
    /** 최초 발화. */
    FIRE,
    /** 발화 지속 중 쿨다운 경과로 재알림. */
    REFIRE,
    /** 발화 → 정상 복구 알림. */
    RECOVER
  }
}
