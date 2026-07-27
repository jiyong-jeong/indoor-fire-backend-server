# 장애 탐지 알람 (Outage Detection Alarms)

> FSIF-1456 — FSIF-1409 권고 3(재발 방지 실행 계획) 후속. 2026-06-23 동반 wedge 장애처럼
> "리소스 알람으로 간접 인지 → 수동 로그 확인" 으로 대응이 늦어지는 문제를, 핵심 장애 신호를
> 수 분 내 직접 탐지해 Slack 으로 즉시 알리는 것으로 개선한다.

## 요약

기존 관측 파이프라인(PromQL 폴링 → Slack, `@Scheduled`)을 그대로 재사용해 **백엔드에서 직접**
3종 신호 중 2종을 구현하고, ELB 5XX 는 CloudWatch 소관이라 DevOps 로 이관한다(아래 가이드).

| # | 신호 | 처리 주체 | 구현 |
|---|------|-----------|------|
| ① | Tomcat busy 스레드 포화 (busy/max > 임계 지속) | **백엔드** | 본 문서 · `OutageDetectionAlarmService` |
| ② | 이벤트 처리량 급락 (`event_request_total` rate 급락) | **백엔드** | 본 문서 · `OutageDetectionAlarmService` |
| ③ | ELB 5XX 급증 | **DevOps (CloudWatch)** | [백엔드 외 처리 가이드](#백엔드-외-처리-가이드--elb-5xx-cloudwatch) |

## 동작 구조

```
OutageDetectionAlarmScheduler (@Scheduled cron, 기본 1분)
   └─ OutageDetectionAlarmService.evaluateAll()
        ├─ PrometheusClient.query(PromQL)   ← Grafana proxy 로 instant query
        ├─ 임계 판정 (순수 static: tomcatSaturated / throughputDropped)
        ├─ 상태 전이 (순수 static: decide → FIRE / REFIRE / RECOVER)
        └─ SlackService.sendMessage(msg, false)  ← 모니터링 채널(slack.channel) 재사용
```

- 스케줄러는 `scheduler.outage-alarm.enabled=true` 인 노드에서만 뜬다(`@ConditionalOnProperty`).
- 발화 상태는 **노드 로컬 in-memory**(`AlarmState`)로 관리한다. (과거 `notification_throttle`
  테이블은 V250902 마이그레이션으로 롤백되어 존재하지 않으므로 DB 스로틀은 쓰지 않는다.)

## ① Tomcat busy 스레드 포화

- **지표**: `tomcat_threads_busy_threads / tomcat_threads_config_max_threads` (`/actuator/prometheus`, 포트 8081).
  → 이슈 본문의 "400" 은 담당자 확인 결과 busy 스레드 포화 지표로 해석한다(HTTP 400 아님).
- **판정 PromQL** (지속성·다중노드 인코딩):
  ```promql
  max(min_over_time((tomcat_threads_busy_threads / tomcat_threads_config_max_threads)[5m:30s]))
  ```
  최근 5분 구간의 비율 **최소값**이 임계를 넘으면 그 5분 내내 임계를 초과했다는 뜻(=지속).
  `max()` 로 두 노드 중 최악 노드를 대표값으로 집계한다.
- **임계/지속**: `> 80%` 가 `5분` 지속(기본값). 평가 주기 1분.
- 발화 시: 스레드풀·업스트림 의존성 점검 유도 메시지.

## ② 이벤트 처리량 급락

- **지표**: `event_request_total` — 신규 Micrometer 카운터. `EventCreationService.createEvent()`
  진입 시(`[EVENT_REQUEST]` 로그와 같은 지점) 증가. Prometheus 에 `event_request_total` 로 노출.
- **판정**: 계절성 기준선(지난주 동시간) 대비 급락.
  ```promql
  # 현재(초당, 전 노드 합)
  sum(rate(event_request_total[5m]))
  # 기준선 = 지난주 동시간
  sum(rate(event_request_total[5m] offset 1w))
  ```
  `current < baseline * 0.3` 이면 급락으로 본다(기본 30% 미만).
- **오탐 방지**:
  - **계절성**: 지난주 동시간과 비교하므로 야간/새벽의 자연스러운 저트래픽을 급락으로 오인하지 않는다.
  - **최소 트래픽 하한**: 기준선이 `분당 30건` 미만이면 판정을 **미평가**로 보류한다(기준선 자체가 낮은 시간대의 노이즈 차단).
  - **연속 확인**: 3회 연속(≈3분) 조건 충족 시에만 발화(`required-consecutive`).
  - **fail-open**: 조회 실패/데이터 없음(신규 지표라 아직 1주 치 데이터가 없는 초기 포함)은 발화하지 않는다.
- 발화 시: 업스트림(AI Box) 요청 중단/수신 경로 장애 점검 유도.

> ⚠️ 기준선에 `offset 1w` 를 쓰므로 이 알람은 **지표 배포 후 약 1주** 뒤부터 실효한다. 그 전에는
> 기준선이 비어 fail-open 으로 발화하지 않는다(오탐 없음). 필요 시 `baseline-offset` 를 `1d` 등으로
> 임시 단축할 수 있다.

## 폭주 방지 · 복구 알림

`decide()` 상태 머신이 공통 처리한다.

- **최초 발화(FIRE)**: 연속 확인 요구치 충족 시 1회.
- **재발화(REFIRE)**: 발화가 지속되면 **쿨다운(기본 30분)** 경과마다 1회씩만 재알림 → 폭주 방지.
- **복구(RECOVER)**: 조건이 **명확히** 해소되면 `✅ ... [복구]` 1회 발송 후 상태 초기화.
- severity 는 발화 메시지에 `[심각]`, 복구는 `[복구]` 로 표기.

### 미평가(unknown) 처리 — 거짓 복구 방지

판정은 **3-state**(위반 / 정상 / **미평가**)로 다룬다. 아래는 정상이 아니라 **미평가**이며, 이때는
상태 전이 없이 **직전 상태를 그대로 유지**한다(발화 중이면 계속 발화, 연속 카운트·쿨다운 기준점 보존).

- PromQL 조회 실패(Grafana 프록시 순간 오류 등) → `query()` 가 `null`
- 데이터 없음/신규 지표
- 처리량 기준선이 최소 트래픽 하한 미만이라 판정 보류

미평가를 "정상(복구)"으로 뭉개면, 발화 중 폴링 1회 실패가 **거짓 `[복구]` 알림 → 재발화 → 플래핑**을
유발하고 재발화 쿨다운이 무력화된다. 따라서 발화(FIRE)만 fail-open 이고, **복구(RECOVER)는 조건이
명시적으로 해소(false)됐을 때만** 트리거한다.

## 설정 레퍼런스

`src/main/resources/application.properties`:

| 키 | 기본값 | 설명 |
|----|--------|------|
| `scheduler.outage-alarm.enabled` | `false` | 알람 스케줄러 on/off. **단일 노드에서만** 켤 것(중복 발송 방지) |
| `scheduler.outage-alarm.cron` | `0 * * * * ?` | 폴링 주기(기본 1분) |
| `alarm.outage.cooldown-minutes` | `30` | 재발화 최소 간격(스로틀) |
| `alarm.outage.tomcat.busy-threshold` | `0.8` | busy/max 임계(0~1) |
| `alarm.outage.tomcat.sustain-minutes` | `5` | 지속 판정 창(분) |
| `alarm.outage.tomcat.required-consecutive` | `1` | 연속 확인 횟수 |
| `alarm.outage.throughput.window-minutes` | `5` | rate 윈도우(분) |
| `alarm.outage.throughput.baseline-offset` | `1w` | 기준선 offset |
| `alarm.outage.throughput.drop-ratio` | `0.3` | 기준선 대비 급락 임계 |
| `alarm.outage.throughput.min-baseline-per-min` | `30` | 오탐 방지 최소 트래픽 하한(분당) |
| `alarm.outage.throughput.required-consecutive` | `3` | 연속 확인 횟수 |

Slack 발송은 기존 `slack.webhook.url` + `slack.channel`(모니터링 채널) 재사용. 별도 채널/웹훅을 두지 않는다.

## 다중 노드 주의

집계 쿼리(`max`/`sum`)는 전 노드를 대상으로 하므로, 여러 노드에서 스케줄러를 동시에 켜면 **동일 알람이
노드 수만큼 중복 발송**된다. `scheduler.outage-alarm.enabled=true` 는 **한 노드에서만** 설정하는 것을
권장한다(docker-compose env 로 노드별 override). 향후 다중 노드 상시화가 필요하면 DB/분산락 기반
리더 선출로 확장한다(현재 범위 밖).

## 백엔드 외 처리 가이드 — ELB 5XX (CloudWatch)

ELB(ALB) 5XX 지표는 백엔드가 스크랩하는 Prometheus(node/tomcat exporter)가 아니라 **CloudWatch**
소관이라 백엔드에서 직접 관측할 수 없다. 담당자 확인 결과 이 항목은 **DevOps 로 이관**한다.

권장 구성(CloudWatch → Slack):

1. **지표**: `AWS/ApplicationELB` 네임스페이스
   - `HTTPCode_ELB_5XX_Count` (ELB 자체 5XX — 대상 없음/포화 등)
   - `HTTPCode_Target_5XX_Count` (백엔드 대상이 반환한 5XX)
2. **알람** (예시 임계, 운영 트래픽에 맞춰 조정):
   - 지표: `HTTPCode_ELB_5XX_Count` + `HTTPCode_Target_5XX_Count` 합(Metric Math `m1+m2`)
   - 통계: `Sum`, 주기 `60s`
   - 조건: `> 50` 이 `3/3` 데이터포인트(3분) 지속 → `ALARM`
   - 낮은 트래픽 오탐 방지: 5XX **비율**(`5xx / RequestCount`)로 대체 가능
3. **알림 연결**: CloudWatch Alarm → SNS 토픽 → **AWS Chatbot(Slack)** 또는 Lambda→Incoming Webhook.
   대상 채널은 백엔드 알람과 동일한 모니터링 채널을 권장(수신 창구 일원화).
4. **복구 알림**: CloudWatch Alarm 의 `OK` 전이도 동일 SNS 로 전달되도록 구성.

이 구성은 IaC(Terraform/CloudFormation) 로 관리하는 것을 권장하며, 백엔드 저장소 범위 밖이다.

## 테스트 / 검증

- 순수 판정·상태 전이 로직은 `OutageDetectionAlarmServiceTest` 로 검증(HTTP/Slack I/O 없음).
- `event_request_total` 노출은 `/actuator/prometheus` 스크레이프로 확인(관측성 문서 참조).
- 실 발화 증적(dev/beta 채널 시험 발사 캡처)은 담당자 요청에 따라 후속으로 남긴다.
