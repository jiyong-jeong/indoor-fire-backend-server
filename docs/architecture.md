# FireScout 3.0 백엔드 — 아키텍처 개요

실내 화재 감지 시스템(FireScout 3.0, 코드명 `indoor_fire`)의 백엔드 서버 아키텍처 문서입니다.
시스템 전반의 구성, 도메인 모델, 핵심 처리 흐름, 횡단 관심사, 운영/배포를 다룹니다.
엔드포인트별 상세 명세는 [api-reference.md](./api-reference.md)를, 통합 테스트는 [e2e-testing.md](./e2e-testing.md)를 참고하세요.

> 본 문서는 소스 코드 분석을 기반으로 작성되었습니다. 최종 갱신: 2026-06-23

---

## 1. 시스템 개요

FireScout 3.0은 현장에 설치된 **AI Box(디바이스)**가 RTSP 카메라 영상을 분석하여
화재/연기를 탐지하면, 백엔드 서버가 이를 수집·검증·기록하고 사용자에게 알림을 전송하는 시스템입니다.

```
 ┌────────────┐   RTSP    ┌──────────────┐  HTTP(이벤트/heartbeat)  ┌──────────────────┐
 │  RTSP 카메라 │ ───────▶ │  AI Box(디바이스) │ ────────────────────▶ │  FireScout 백엔드   │
 └────────────┘           └──────────────┘                         │  (Spring Boot)    │
                                                                    └───────┬──────────┘
        ┌──────────────────────────┬───────────────────┬───────────────────┤
        ▼                          ▼                   ▼                   ▼
  ┌───────────┐            ┌──────────────┐     ┌────────────┐      ┌──────────────┐
  │ PostgreSQL │            │ 추론(VLM) 서버 │     │  AWS S3    │      │ 알림(FCM/메일/ │
  │ (+pgvector)│            │ (외부 HTTP)   │     │ (이미지 저장) │      │  Slack)       │
  └───────────┘            └──────────────┘     └────────────┘      └──────────────┘
                                                                            │
                                                              ┌─────────────┴────────────┐
                                                              ▼                          ▼
                                                      ┌──────────────┐          ┌──────────────┐
                                                      │ 사용자 앱/웹    │          │ Grafana/      │
                                                      │ (External API)│          │ Prometheus    │
                                                      └──────────────┘          └──────────────┘
```

- **External API**: 사용자 앱/웹, AI Box(디바이스)가 호출하는 외부 공개 API
- **Internal API**: 관리자(어드민) 콘솔이 호출하는 내부 관리 API (`/admin/**`)

### 기술 스택

| 구분 | 사용 기술 |
|------|-----------|
| 언어/런타임 | Java 17 |
| 프레임워크 | Spring Boot 3.2.12 (Web, Security, Data JPA, WebFlux) |
| 데이터베이스 | PostgreSQL (+ pgvector / Hibernate Vector 6.4.4) |
| 마이그레이션 | Flyway 10.19.0 |
| 인증 | Spring Security + JJWT 0.11.5 (JWT) |
| API 문서 | Springdoc OpenAPI 2.1.0 (Swagger UI: `/api/doc`) |
| 외부 연동 | Firebase Admin SDK 9.2.0, AWS S3, AWS SES(SMTP), Slack, GitHub Actions, Grafana/Prometheus |
| 이미지 처리 | Thumbnailator 0.4.14 |
| 테스트 | JUnit 5, Testcontainers (PostgreSQL) |

---

## 2. 패키지 구조

```
src/main/java/com/alchera/indoor_fire/
├── config/          # 설정 (security, s3, smtp, async, jpa, swagger, multipart, rest ...)
├── controller/
│   ├── external/    # 외부 API (account, camera, client, device, event, health, login, monitoring, notification, user)
│   └── internal/    # 내부 관리 API (account, camera, client, device, event, monitoring, report, slack, user, version)
├── database/
│   ├── entity/      # JPA 엔티티 (18종)
│   ├── repository/  # Spring Data JPA 리포지토리
│   ├── types/       # Enum / 임베디드 타입 (UserRole, CameraType, HitlStatus, Detection ...)
│   ├── converter/   # JPA AttributeConverter
│   └── custom/      # 커스텀 쿼리 구현
├── dto/             # 요청/응답 DTO (request/external, request/internal, response/...)
├── interceptor/     # AuthInterceptor, ApiHistoryInterceptor
├── scheduler/       # 배치 스케줄러 5종
├── runner/          # ApplicationRunner (기동 시 초기화)
├── service/         # 비즈니스 로직 (도메인별)
└── util/            # JWT, 암호화, 비밀번호, 로깅, 검증 유틸
```

URL 경로에는 **전역 context-path/prefix가 없습니다.** 컨트롤러의 `@*Mapping` 경로가 곧 실제 호출 경로입니다
(예: `POST /login`, `GET /cameras`, `POST /admin/cameras`). README나 일부 구버전 문서의 `/api/external/...` 표기는 실제 라우팅과 다릅니다.

---

## 3. 도메인 모델

### 3.1 핵심 엔티티 관계

```
Client (고객사) 1──N Device (AI Box) 1──N Camera (카메라)
   │                                          │
   │ 1──N User (사용자)                         │ 1──1 recentEvent
   │       │                                   ▼
   │       │ 1──N UserFirebaseTokens        Event (화재 이벤트) ──── InferenceLog (추론 로그)
   │       │ 1──N UserEventCheckHistories                              │
   │       └─ Session (로그인 세션)                                      │
   │                                                                   │
   └──(SPECIAL_CARE) Hitl (사람 검수) N──1 HitlUser (검수자) ◀──────────┘
```

### 3.2 주요 엔티티

| 엔티티 | 설명 | 핵심 필드 |
|--------|------|-----------|
| **Client** | 고객사(현장) | `name`(자동 생성 `A{우편번호}{순번}`), `customerType`(GENERAL/SPECIAL_CARE), `isDemoMode`, `isCommissioningMode`, `isFireAlertEnabled`, soft-delete |
| **Device** | AI Box | `name`, `connectionStatus`(CONNECTED/FAILED/UNKNOWN), `lastConfigAt`, 임계값(fire/smoke/person/plate), bypass 플래그, 버전(aiBox/detectionApi), `accessPassword`(암호화), soft-delete |
| **Camera** | 카메라 | `streamingInfo`(RTSP URL), `networkInfo`, `positionInfo`(building/floor/detail), `type`(NORMAL/FISHEYE/DEWARPED_FISHEYE), `eventThreshold`, `status`(활성/비활성), `lastProcessedAt`, soft-delete |
| **Event** | 화재 감지 이벤트 | `camera`, `device`, `eventTime`, `imagePath`(S3), `isVisible`, `isCommissioningMode` |
| **InferenceLog** | 추론/검출 로그 | AI Box·VLM 검출 결과(fire/smoke/person/plate confidence, Detection 박스 배열), 단계별 타임스탬프, `alarmThreshold`, `eventId`, `hitlId`, `passedHitl` |
| **Hitl** | 사람 검수(Human-In-The-Loop) | `camera`, `event`, `handler`(HitlUser), `status`(PENDING/CONFIRMED/FALSE_ALARMS), `type`(NORMAL/DEMO_MODE), `detectImagePath` |
| **User / HitlUser** | 사용자 / 검수자 | `loginId`, `role`(ADMIN/USER/GUEST), 암호화 비밀번호+salt, `tempPassword`, soft-delete |
| **Session** | 로그인 세션 | `jwtToken`, `platformType`, `expiredAt`, (user_id, platform_type) 유니크 |
| **DeviceMonitoring** | 디바이스 성능 통계 | 프레임 캡처 성공률, 처리/검출/익명화 시간, 필터링율 등 |
| **DisconnectedCamera** | 끊긴 카메라 기록 | DeviceMonitoring/Camera/Device 참조 |
| **Version** | AI Box / Detection API 버전 | `version`, `serviceTarget`, 임계값 기본값 |
| **WeeklyReportHistory(+Recipient)** | 주간 리포트 발송 이력/수신자 | 기간, 상태, 트리거 유형, 수신자 목록 |
| **ApiHistories** | API 호출 이력 | clientId, deviceId, apiName, 시간, 상태 |

### 3.3 공통 설계 패턴

- **Soft delete**: Client/Device/Camera/User 등은 `isDeleted` + `deletedAt`로 논리 삭제하며 일반 조회에서 자동 제외됩니다.
- **Demo mode**: Client/Camera 단위 `isDemoMode`. Device는 데모 진입 시 기존 bypass 설정을 `preDemo*` 필드에 보관했다가 종료 시 복구합니다.
- **Commissioning mode**: Client 단위 시운전 모드. 해당 이벤트는 `isCommissioningMode=true`로 기록되고 사용자 조회 API에서 제외됩니다. 또한 시운전 중에는 AI Box 이벤트(`POST /events`)의 **앱 푸시(FCM)를 발송하지 않습니다**(FSIF-1495). 이벤트 레코드 생성·Slack 알림은 그대로 유지되며, 데모(시연) 모드가 시운전보다 우선순위가 높아 데모 모드일 때는 시운전이어도 앱 푸시를 정상 발송합니다.
- **임계값(threshold)**: Camera `eventThreshold`(0.0~1.0)로 이벤트 생성 여부를 판정하며, `isAutoThresholdAdjustment` 시 자동 보정됩니다.

---

## 4. 핵심 처리 흐름

### 4.1 인증/인가

1. `POST /login` — `clientName` + `loginId` + `password` 검증. 비밀번호는 `password+salt`를 해시하여 비교합니다.
2. 검증 성공 시 `JwtUtil`이 `userId`, `clientId`, `isTempPassword`, `sessionId`를 claim으로 담은 JWT를 발급하고 `Session`에 저장합니다.
3. 이후 모든 요청은 `AuthInterceptor`(`/**`에 적용, 제외: Swagger·`/login`·`/clients/check`·`/alchera-health`)가 `Authorization: Bearer <token>`을 검증하고 claim을 request 속성(`clientId`/`userId`/`deviceId`)에 주입합니다.
4. `/admin/**` 엔드포인트는 추가로 `clientService.isAdminClient(clientId)`로 관리자 권한을 확인합니다(미충족 시 `CODE_02`).
5. AI Box(디바이스)는 별도 발급된 디바이스 토큰(`deviceId`/`clientId` 포함)으로 인증합니다.

토큰 만료(`jwt.expiration`, 기본 180일) 시 재로그인이 필요하며, 만료/위조 토큰은 `CODE_03`으로 응답합니다.

### 4.2 이벤트 수집 → 추론 → HITL 파이프라인

AI Box가 화재 후보 프레임을 `POST /events`(멀티파트: `eventInfo` JSON + `image`)로 전송하면 다음 순서로 처리됩니다.

```
이미지 검증(magic number) ─▶ 카메라/권한 확인 ─▶ 검출 영역 사전 필터링
        ─▶ 추론(VLM) 호출 ─▶ InferenceLog 기록 ─▶ 이벤트 생성 여부 판정 ─▶ 분기
```

- **검출 영역 사전 필터링**: 전체 이미지 대비 검출 영역 비율이 `fire.event.detection.min-area-percentage`(기본 0.4%) 미만이면 추론을 건너뛰고 `InferenceLog`만 남깁니다(리소스 절약·오탐 감소).
- **추론(VLM)**: `service.inference.server.url`로 이미지를 전송해 화재 여부/신뢰도를 받습니다. `device.isVlmBypass=true` 또는 요청의 `byPassInference=true`면 추론을 우회합니다.
- **이벤트 생성 분기**
  - **GENERAL 고객 / 데모(HITL 우회)**: 즉시 `Event` 생성 → 이미지 S3 업로드 → FCM/Slack 알림 → (자동 보정 활성 시) 임계값 조정
  - **SPECIAL_CARE 고객**: `Hitl`(status=PENDING) 생성 후 사람 검수 대기. 검수 승인 시 `POST /internal/events/hitl`로 `Event`를 생성하고 알림을 발송
  - 임계값 미달 등으로 이벤트가 불필요하면 `InferenceLog`만 저장

S3 저장 경로는 `events/{clientId}/{cameraId}/{YYYY}/{MM}/{DD}/{eventId}` 형태로 날짜 기반 파티셔닝됩니다.

### 4.3 디바이스 Heartbeat & 카메라 자동 비활성화

- **Config heartbeat**: AI Box가 주기적으로 `POST /devices/config`를 호출하면 `Device.lastConfigAt`이 갱신되고 `connectionStatus`가 CONNECTED로 복구됩니다.
- **타임아웃 감지**: 스케줄러(`device.config.heartbeat.check.interval.ms`, 기본 30초)가 `device.config.heartbeat.timeout.seconds`(기본 180초)를 초과한 디바이스를 FAILED로 전이시키고 소속 카메라를 일괄 비활성화합니다.
- **카메라 비활성 임계값**: `lastProcessedAt`이 `camera.inactive.threshold.minutes`(기본 1440분=24시간)를 초과하면 `status=false`로 전환됩니다.
- 멀티 인스턴스 환경에서 중복 처리를 막기 위해 PostgreSQL **Advisory Lock**을 사용합니다.

### 4.4 알림 시스템

| 채널 | 용도 | 비고 |
|------|------|------|
| **Firebase(FCM)** | 사용자 앱 푸시 | 토큰을 `user_firebase_tokens`에 등록. 사용자/클라이언트/전체 단위 발송. iOS·Android·Web 별 페이로드 구성. 발송 실패 토큰은 자동 삭제 |
| **이메일(AWS SES)** | 임시 비밀번호, 주간 리포트 | Thymeleaf 템플릿(`resources/email/*.html`). 환경(dev/qa/prod)에 따라 리다이렉트 URL 치환 |
| **Slack** | 화재 알림, 모니터링/버전/끊긴 카메라 알림 | Webhook/봇 토큰. AI 모델 감지/HITL 검수 구분, beta·demo 환경별 채널 |

화재 알림(앱 푸시)은 `client.isFireAlertEnabled=true` 이고 요청 `sendNotification=true`일 때만 발송됩니다. 추가로 AI Box 이벤트(`POST /events`) 경로에서는 **시운전 모드(`client.isCommissioningMode=true`, 현재값 기준) 중이면 앱 푸시를 억제**합니다(FSIF-1495). 단 데모(시연) 모드(`client.isDemoMode=true`)가 시운전보다 우선하므로 데모 모드일 때는 시운전이어도 정상 발송하며, Slack 알림·이벤트 레코드 생성은 억제 대상이 아닙니다. 이 억제는 AI Box 경로 한정으로, 수동 생성(`POST /events/cameras/{id}`)·HITL(`POST /internal/events/hitl`) 경로에는 적용되지 않습니다.

### 4.5 모니터링 / 리포트

- **디바이스 리소스 상태**(`GET /admin/report/resource-status`): Grafana/Prometheus에서 디바이스별 CPU/메모리/스토리지 사용률을 조회해 NORMAL/CAUTION/WARNING 등급을 부여합니다(worst-case 기준).
- **Prometheus target 상태**(`GET /admin/report/prometheus-targets`): 전체 target의 up/down 및 디바이스 연결 여부를 집계합니다.
- **주간 리포트**: 고객사별 통계를 미리보기(JSON)/다운로드(HTML)/확정 발송하며 `WeeklyReportHistory`에 이력을 남깁니다. **탐지 수 집계 소스 교체(FSIF-1467)**: HITL 운영중지 이후 신규 CONFIRMED 가 발생하지 않아 모든 고객사 탐지 수가 상시 0건이 되던 문제(FSIF-1302 의 전 고객사 확대)로, '화재로 판단되는 N건 감지' 수치(client 단위 `weeklyDetectionCount` · 카메라별 `alarms`)와 최초 탐지 시각·대표 이미지의 소스를 **HITL(CONFIRMED) 기준에서 `event` 테이블 기준으로 교체**했습니다. 담당자 확정에 따라 탐지 수(`weeklyDetectionCount`)는 고객 직접 조치(`weeklySelfActionCount`)와 동일한 event 집계(`EventRepository.countByClientIdAndEventTimeBetween`)를 사용하며, HITL(CONFIRMED)은 더 이상 참조하지 않습니다. event 집계는 **가시 이벤트(`isVisible=true`)·시운전 제외(`isCommissioningMode=false`)** 만 대상으로 하고(비가시 SPECIAL_CARE 건은 리포트에 노출·집계되지 않음), **삭제 카메라/장비(`camera.isDeleted`/`device.isDeleted`)** 는 제외해 카메라별 목록(`findAllByClientForReport`)과 집계 기준을 일치시킵니다. 카메라 카드의 탐지 수·최초 탐지 시각·대표 이미지는 `EventRepository`의 `countAlarmsByCamera` / `findFirstAlarmByCamera` / `findRepresentativeImageEvent`(각각 `Event.eventTime` / `Event.imagePath` 사용)로 조회합니다. '카메라별 대표 탐지 이미지' 목록에는 **탐지(event)가 있는 카메라만** 포함하며(`WeeklyReportQueryService.getCameraReports`가 탐지 0건 카메라를 제외 — FSIF-1420), 탐지 카메라가 없으면 리포트 HTML이 빈 상태(empty view)를 노출합니다. 전체 카메라 수(`meta.totalCameras`)는 탐지 0건 카메라를 포함한 값(`countCamerasForReport`)으로 별도 산출해 '이상 없음' 카운트를 유지합니다. 배포 타이밍상 첫 금요일 자동 발송 전 반영이 어려운 경우를 대비해, 기본값으로 자동 발송 스케줄러를 비활성화(`scheduler.weekly-report.enabled=false`, env `SCHEDULER_WEEKLY_REPORT_ENABLED`)해 두었습니다. 과거 스냅샷(`weekly_report_history.weekly_detection_count`)은 집계 정의만 바뀌므로 백필하지 않습니다. **시간대(KST) 정합성(FSIF-1462)**: `detectedAt`·`eventTime` 등 timestamp 컬럼은 DB에 UTC로 저장되므로, 리포트에서 다루는 모든 시각을 공용 유틸 `util.time.KstTime`으로 KST(Asia/Seoul) 기준으로 맞춥니다. ① 카메라별 최초 '탐지 시각' 표시는 `KstTime.formatKst`로 UTC→KST 변환 후 `yyyy.MM.dd HH:mm`으로 포맷하고(값만 KST, 포맷 유지), ② 집계 대상 기간 경계는 KST 날짜(`startDate`/`endDate`)를 `KstTime.kstStartOfDayToUtc`/`kstEndOfDayToUtc`로 UTC 경계(전날 15:00 ~ 당일 14:59:59)로 환산해 조회하므로 '이번 주에 포함되는 이벤트' 범위가 9시간 어긋나지 않습니다(`WeeklyReportBuilder`).
- **주간 리포트 발송 결과 노티(FSIF-1437)**: 전체 활성 고객사 발송이 끝나면 `WeeklyReportScheduler`가 고객사별 결과를 집계(`WeeklyReportDispatchSummary`)해 전용 Slack webhook(`slack.webhook.weekly-report.url`)으로 요약을 1회 발송합니다(`WeeklyReportSummaryNotifier`). 고객사는 ①발송 성공(`SUCCESS`) ②발송됨·부분 데이터 미수집(`SENT_DATA_INCOMPLETE` — 이메일은 정상 발송됐으나 직전 7일 하드웨어 리소스를 하나도 수집하지 못한 device가 하나라도 있는 경우, `HwUnit`의 cpu/mem/storage가 모두 null) ③발송 실패(이메일 발송 FAILED) ④수신자 없음(미발송, SKIPPED) ⑤데이터 미수집(`SKIPPED_NO_DATA` — job은 있으나 무데이터, 미발송) ⑥판정 제외(`SKIPPED_UNASSIGNED` — 모니터링 device 전무·prometheusJob 미설정, 미발송)로 분류합니다. 노티는 **발송 성공**과 **미발송** 2개 상위 그룹으로 집계합니다(2026-07-14 피드백 재분류): '발송 성공'은 `SUCCESS + SENT_DATA_INCOMPLETE` 합이며 그 하위 "그 중 부분 데이터 미수집(device 지표만 비어있는 고객사): N" 줄로 별도 안내하고(🟡 명단, 비-실패 톤 — FSIF-1450), '미발송'은 수신자 없음 + 데이터 미수집(job 있으나 무데이터) + 판정 제외(prometheusJob 미설정) + 기타 발송 실패(SMTP)의 합이며 각 사유를 하위 줄로 나눠 표기합니다. 각 사유별 고객사 명단(🟡/🚫/🟣/🟠/⚪)을 디버깅용으로 함께 첨부합니다(담당자 답변 4). 데이터 미수집과 판정 제외가 혼재된 고객사(모니터링 device 일부 무데이터 + prometheusJob 미설정 device 혼재)는 모니터링 device가 하나라도 있으면 '데이터 미수집', 전무하면 '판정 제외'로 집계합니다(`NoDataClientEvaluator` 분기 순서와 동일). 발송된 고객사의 `prometheusJob` 미설정 device를 device 단위로 나열하던 ℹ️ 정보 섹션은 판정 제외가 고객사 단위 미발송 카운트가 되면서 제거했습니다. 표시 문구는 '발송'으로 통일했습니다(내부 식별자·이력 저장값은 불변 — 담당자 답변 6). 데모 모드 고객사는 시연용 임시 모드로 이 기능과 무관하며 리포트가 정상 발송되므로 발송 결과에 따라 일반 고객사와 동일하게 분류합니다(미발송 아님). 시운전 모드(`isCommissioningMode=true`) 고객사는 리포트를 수신할 사용자가 아직 없는 상태가 정상이므로, **이메일을 아예 발송하지 않고**(FSIF-1464 담당자 답변 7 — 시운전 고객사는 무조건 미발송) 발송 결과 요약 집계(발송 성공/미발송 카운트·명단)에서도 완전히 제외합니다(FSIF-1445/1464 — 2026-07-14 피드백 답변 1 그대로 유지). 실패 0건이어도 요약은 항상 발송하고, 메시지 타이틀에는 모드(PROD/QA/DEV/LOCAL)를 표시합니다.
  - **삭제 device 제외(후속)**: 스케줄러가 `is_deleted=false`로 조회하더라도 legacy 데이터에서 플래그 누락 후 이름만 소프트삭제 마커(`_deleted_`)로 rename 된 사례가 남아 노티(판정 제외 목록)에 노출되던 문제를 `WeeklyReportDispatchOutcome`에서 이름 마커 기준으로 한 번 더 방어해 제외합니다. 또한 삭제 device 의 `prometheusJob`이 리포트 `hwUnits`에 null 지표로 남아 '데이터 미수집' 목록에 raw job ID 로 새어나가지 않도록, 삭제 device 의 job 을 별도 제외 집합으로 모아 `collectUndetected`에서 걸러냅니다(리뷰 반영).
  - **빈 문자열 `prometheusJob` 처리(FSIF-1460)**: `prometheusJob`이 **빈 문자열('')** 인 device는 `null`과 동일하게 **미설정**으로 취급합니다. 이전에는 `WeeklyReportQueryService.getHwUnits`만 `!= null` 로 걸러 ''인 device가 통과해 `id=''`·지표 전부 null 인 `HwUnit`이 생겼고, 그 결과 같은 device가 '데이터 미수집'(`collectUndetected`)과 '판정 제외'(`classify`)에 **중복 집계**되며 노티에 디바이스명이 공백으로 표기됐습니다. 판정을 `Device.hasPrometheusJob()` 공통 헬퍼(`prometheusJob != null && !isBlank()`)로 통일해 `WeeklyReportQueryService` · `WeeklyReportDispatchOutcome` · `DeviceResourceStatusService` · `PrometheusTargetService` 가 모두 같은 기준을 쓰도록 했습니다. 빈 문자열 job device는 `hwUnits`에서 빠지므로 리포트 이메일의 총 기기 수에서도 제외됩니다(의도된 동작 — 지표 없는 기기는 노출하지 않음). DB 값 `''`→`NULL` 정규화는 별도 카드로 분리했습니다.
  - **송신 실패 사유 한글화(후속)**: 원문 SMTP 에러는 발송 히스토리/로그에만 보존하고, Slack 노티에는 `WeeklyReportEmailErrorClassifier`가 매핑한 한글 사유(인증 실패 / 수신자 주소 오류 / 연결·타임아웃 / 메일박스 없음·용량초과 / 스팸 차단·거부 / 미분류 시 "메일 발송 오류(기타)")만 노출합니다.
  - **데이터 미수집 고객사 발송 제외(FSIF-1464)**: 데이터를 수집하지 못한 고객사에 리포트를 보내면 하드웨어 리소스 영역이 empty view로 발송되므로, 발송 **전**에 미수집 고객사를 판정해 이메일을 **아예 발송하지 않습니다**(완전 미발송, 담당자 답변 3). 판정은 device 단위로 두 신호를 **모두** 봅니다(`NoDataClientEvaluator`): ⓐ 직전 7일 CPU/Mem/Storage 평균이 모두 null(`HwUnit` 지표 없음), ⓑ Prometheus target health가 `up`이 아님(`PrometheusClient.getTargetHealth`로 발송 1회당 1번 조회). **device 미수집 = ⓐ AND ⓑ** — 지표가 하나라도 있거나 target이 up이면 수집으로 봅니다("5분이라도 데이터가 있으면 발송", 담당자 답변 5, 별도 신규 고객사 유예 없음). 고객사는 `prometheusJob`이 설정된 device 중 **하나라도** 미수집이면(부분 미수집, 담당자 답변 2) 발송 대상에서 제외합니다. `prometheusJob` 미설정·삭제(`_deleted_`/`is_deleted`) device는 개별 device 판정에서 제외합니다. **'판정제외' 고객사도 발송 제외(FSIF-1464 후속·옵션 A)**: device는 있으나 모니터링 대상(`prometheusJob`) device가 하나도 없는 고객사는 `getHwUnits`가 유닛을 만들지 않아 HW 섹션이 항상 empty view(`chartUnits` 0개)로 발송됩니다 — 이 이슈가 막으려던 CS 케이스 그 자체이므로, 이런 고객사도 미수집과 동일하게 이메일을 발송하지 않습니다. 발송 요약 노티에서는 '데이터 미수집'(job은 있으나 무데이터)과 구분해 **판정 제외**(`SKIPPED_UNASSIGNED`)로 별도 집계합니다(2026-07-14 피드백 재분류). 이 제외는 실시간 수집 상태가 아니라 '모니터링 대상 부재'라는 구조적 사실에 근거하므로 target health와 무관하게(전체 스크레이프 장애 오탐이 아님) 적용하며, device가 아예 없는 고객사는 기존 동작을 유지합니다(제외하지 않음). 제외된 고객사는 Slack 노티 개요의 "미발송 > 그 중 판정 제외(prometheusJob 미설정): N"과 🟣 "판정 제외로 미발송한 고객사" 명단(해당 device 목록 포함)으로 운영자가 확인할 수 있게 별도 표기하고, '데이터 미수집' 고객사는 "미발송 > 그 중 데이터 미수집(job이 있으나 데이터 없음): N"과 🚫 명단으로 표기합니다(담당자 답변 6). **안전장치(fail-open)**: target health 신호를 신뢰할 수 없으면 미수집 판정을 전 고객사에 대해 보류하고 발송을 유지합니다. 판정 신뢰 여부는 `TargetHealth.hasHealthySignal()`(조회 성공 **AND** `up`인 job이 하나 이상)으로 판단합니다. 즉 ①조회 통째 실패(`reachable=false`, active target 0건)뿐 아니라, ②`getAllTargets`가 `?state=active`로 조회하는데 Prometheus는 **health=down인 target도 activeTargets에 포함**해 반환하므로 "Prometheus 프로세스는 살아있으나 전 타깃이 down"인 지속형 스크레이프 장애(=조회는 되나 `up`인 job 0건)도 보류 대상입니다. up인 target이 하나도 없다는 것은 특정 고객사만 down이라기보다 전체 스크레이프 장애일 가능성이 높아, 이때 down 신호를 그대로 믿으면 다수 고객사 리포트가 조용히 미발송되기 때문입니다(초기 구현은 `reachable`만 보아 ②를 놓쳤음 — FSIF-1464 리뷰 반영). 반대로 up인 job이 하나라도 있으면 Prometheus는 정상 동작 중이라 개별 device의 down을 신뢰합니다. 안전장치 발동 시 스케줄러가 `WARN` 로그를 남겨 운영자가 확인할 수 있습니다. 또한 시운전(commissioning) 미발송 시에도 `INFO` 로그를 남겨, 운영자가 라이브 고객사를 재시운전 상태로 되돌려 리포트가 끊긴 경우를 로그로 추적할 수 있게 합니다(리뷰 반영). 판정은 스케줄러 배치 발송(`sendReports`)에만 적용되며, 관리자가 단건으로 트리거하는 수동 발송(`sendReportForClientId`)에는 적용하지 않습니다.
  - **메시지 포맷(후속)**: 가독성을 위해 Slack **Block Kit**(헤더·구분선·굵은 섹션)으로 구성하고, 긴 명단은 section 3000자 제한을 넘지 않도록 여러 블록으로 분할합니다. 명단 여러 줄을 뭉치는 분할뿐 아니라 **단일 라인 하나가 상한(2900자)을 넘는 경우에도 그 라인을 상한 이하 조각으로 하드 분할**해, device 가 많은 대형 고객사의 한 줄 명단이 3000자를 초과해 payload 전체가 Slack 에 거부(400)되어 노티가 통째로 소실되던 경로를 막습니다(리뷰 반영). Block Kit 미지원 클라이언트를 위해 동일 내용을 순수 텍스트로 top-level `text` fallback 에 함께 싣습니다.
- **API 히스토리**: `ApiHistoryInterceptor`로 호출 메타를 기록할 수 있습니다(현재 코드상 인터셉터 등록은 비활성 상태).

---

## 5. 배치 스케줄러

| 스케줄러 | 주기(cron 기본값) | 활성화 키 | 역할 |
|----------|-------------------|-----------|------|
| `MonitoringReportScheduler` | `0 0 7 * * ?` (매일 07:00) | 항상 | 전일 대비 디바이스 메트릭 임계값 위반 Slack 알림 |
| `DisconnectedCameraScheduler` | `0 0 9 * * ?` (매일 09:00) | `scheduler.disconnected-camera.enabled` | 전일 끊긴 카메라 집계 후 고객사별 Slack 알림 |
| `VersionCheckScheduler` | `0 0 9 * * ?` (매일 09:00) | `scheduler.version-check.enabled`(기본 true) | 디바이스 AI Box/Detection API 버전을 최신과 비교, 구버전 Slack 알림 |
| `DemoUploadAuditScheduler` | `0 0 9 * * ?` (매일 09:00 KST) | `scheduler.demo-upload-audit.enabled` | 실시간 업로드 옵션(`is_captured_image_upload`) ON device 를 CS 실무자(채널/그룹 멘션)에게 Slack 알림 (FSIF-1453) |
| `WeeklyReportScheduler` | (수동 트리거) | — | `@Scheduled` 없음. 관리 API로 주간 리포트 발송 수행 |

- **실시간 업로드 옵션 일일 감사(FSIF-1453)**: `DemoUploadAuditScheduler`가 매일 09:00 KST 에 `DemoUploadAuditService`를 호출해, 삭제되지 않은 전체 device 중 `is_captured_image_upload=true` 인 목록을 집계합니다. 시연용 옵션이 켜진 채 방치된 device 를 24시간 내 발각하기 위한 조치입니다(6/23 근본 원인 재발 방지). 결과는 전용 incoming webhook(`slack.webhook.url.audit`)으로 발송합니다. 담당자 결정(FSIF-1453 #4)에 따라 이슈 제시 URL 을 기본값으로 커밋해(다른 slack webhook 들과 동일 컨벤션) 별도 주입 없이 out-of-the-box 로 동작합니다. 프로퍼티가 빈 값이면 감사 알림이 조용히 skip 되므로, 그 경우 `SlackService.init()`이 기동 시 ERROR 로그로 즉시 경고합니다(FSIF-1453 리뷰 반영). ON device 가 **0대여도 '이상 없음' 리포트를 매일 발송**합니다(감사가 매일 돌았음을 증적으로 남김). 알림에는 CS 실무자 연결용 채널/그룹 멘션(`slack.webhook.audit.mention`, 기본 `<!channel>`), device 의 name·description(+고객사·캡처 주기), 그리고 조치 가이드(Backoffice 옵션 관리에서 '실시간 업로드' 옵션 OFF)를 포함합니다. 환경 라벨(QA/PROD)은 기존 `getEnvironmentFromUrl()`(`service.api.service.url` 기반)을 재사용합니다. 시연 종료 운영 절차는 [demo-shutdown-checklist.md](./demo-shutdown-checklist.md) 참고.

디바이스 Heartbeat·카메라 비활성 감지는 별도 서비스 스케줄러에서 `fixedRate` 기반으로 동작합니다(4.3 참고).

---

## 6. 횡단 관심사 (Cross-cutting)

- **공통 응답/에러 포맷**: 모든 응답은 `BaseResponseEnumCode`(0=SUCCESS, `CODE_01`~`CODE_13`)를 사용하며, `GlobalExceptionHandler`가 `FireScoutError`를 정의된 code/HTTP 상태로, 그 외 예외는 500 계열로 변환합니다. (코드표는 [api-reference.md](./api-reference.md#공통-응답-코드) 참고)
- **보안**: Spring Security CSRF 비활성, 요청 자체는 모두 통과시키고 `AuthInterceptor`에서 세분화 인가. CORS는 모든 origin/method 허용 + credentials.
- **비동기 처리**: `AsyncConfig`(`@EnableAsync`) — core 4 / max 8 / queue 500, prefix `inference-log-`. 추론 로그 저장 등 후처리에 사용.
- **Swagger**: `/api/doc`. Bearer JWT + `X-Request-Source` 헤더 스키마 정의.
- **JPA/Flyway**: `ddl-auto=validate`(스키마는 Flyway가 관리), Hibernate 배치 insert/update(batch_size=100).
- **인터셉터**: `AuthInterceptor`(활성) / `ApiHistoryInterceptor`(현재 비활성).
- **멀티파트**: 최대 파일/요청 10GB, 비동기 요청 타임아웃 600초.

---

## 7. 설정 레퍼런스 (주요 키)

> 비밀 값(자격증명·토큰·키·DB/Webhook URL)은 `application.properties` 및 `application-private.properties`로 관리하며 **저장소에 커밋하지 않습니다.** 아래는 비밀이 아닌 동작 설정 키만 정리한 것입니다.

| 설정 키 | 기본값 | 의미 |
|---------|--------|------|
| `spring.application.name` | `indoor_fire` | 애플리케이션 이름 |
| `jwt.expiration` | `15552000000` | JWT 만료(ms, 180일) |
| `jwt.refreshExpiration` | `3600000` | 리프레시 토큰 만료(ms, 1시간) |
| `spring.datasource.hikari.maximum-pool-size` | `100` | 커넥션 풀 최대 |
| `spring.datasource.hikari.minimum-idle` | `10` | 커넥션 풀 최소 유휴 |
| `spring.jpa.hibernate.ddl-auto` | `validate` | 스키마는 Flyway로만 변경 |
| `spring.flyway.baseline-on-migrate` | `true` | 기존 스키마 baseline 후 마이그레이션 |
| `spring.servlet.multipart.max-file-size` | `20MB` | 업로드 최대 파일 크기 (FSIF-1415 포스트모템 최종값, 이미지 실측 <2MB) |
| `spring.servlet.multipart.max-request-size` | `25MB` | 업로드 요청 최대 크기 (FSIF-1415 포스트모템 최종값) |
| `server.tomcat.max-http-form-post-size` | `25MB` | 비-멀티파트 form-post 한도 (multipart 요청 한도와 정합) |
| `server.tomcat.connection-timeout` | `60000` | 커넥션 타임아웃(ms). recv 24초 관측 → 60s면 정상 통과·비정상 컷 (FSIF-1415) |
| `spring.mvc.async.request-timeout` | `60000` | 비동기 요청 타임아웃(ms) (FSIF-1415) |
| `server.tomcat.accept-count` | `200` | accept 큐(SYN backlog) 길이 (6/23 SYN flood 완화) |
| `server.tomcat.threads.max` | `400` | 워커 스레드 최대. 본문 수신에 묶이는 스레드가 많아 2배 상향 (FSIF-1415) |
| `server.tomcat.threads.min-spare` | `20` | 최소 유휴 스레드. 버스트 시 생성 지연 완화 (FSIF-1415) |
| `server.tomcat.max-connections` | `10000` | 동시 커넥션 최대. 수용 여유 확대 (FSIF-1415) |
| `camera.inactive.threshold.minutes` | `1440` | 카메라 비활성 임계값(분) |
| `camera.inactive.check.interval` | `300000` | 카메라 비활성 체크 주기(ms) |
| `device.config.heartbeat.timeout.seconds` | `180` | 디바이스 heartbeat 타임아웃(초) |
| `device.config.heartbeat.check.interval.ms` | `30000` | heartbeat 체크 주기(ms) |
| `fire.event.detection.min-area-percentage` | `0.4` | 검출 영역 사전 필터 임계값(%) |
| `service.inference.server.url` | (환경별) | 추론(VLM) 서버 URL |
| `spring.application.event.interval.sec` | `0` | 동일 카메라 이벤트 최소 간격(초) |
| `scheduler.version-check.enabled` | `true` | 버전 체크 스케줄러 활성화 |
| `scheduler.version-check.cron` | `0 0 9 * * ?` | 버전 체크 cron |
| `scheduler.demo-upload-audit.enabled` | `true` | 실시간 업로드 옵션 일일 감사 스케줄러 활성화 (FSIF-1453) |
| `scheduler.demo-upload-audit.cron` | `0 0 9 * * ?` | 업로드 옵션 감사 cron (KST 기준) |
| `slack.webhook.url.audit` | 이슈 제시 URL(커밋됨) | 감사 알림 전용 webhook(다른 slack webhook 들과 동일 컨벤션). 빈 값이면 기동 ERROR 로그·알림 skip |
| `slack.webhook.audit.mention` | `<!channel>` | 감사 알림 CS 실무자 연결용 채널/그룹 멘션 (비밀 아님) |
| `demo.mode.vlm.bypass` | `true` | 데모: VLM 호출 우회 |
| `demo.mode.inference.bypass` | `true` | 데모: 추론 서버 호출 우회 |
| `demo.mode.anonymization.bypass` | `true` | 데모: 익명화 우회 |
| `demo.mode.hitl.bypass` | `true` | 데모: HITL 우회 — 데모 이벤트를 HITL 경유 없이 즉시 알람 경로로 직행. 배포 시 `DEMO_MODE_HITL_BYPASS=true` 로 영구화(FSIF-1468). 이 경로의 데모 이벤트는 자동 임계값 조정에서 제외된다. |
| `logging.level.root` | `WARN` | 루트 로깅 레벨 |

---

## 8. 데이터베이스 마이그레이션

- **도구**: Flyway (`src/main/resources/db/migration/`)
- **명명 규약**: `V<날짜/버전>__<설명>.sql` (예: `V250228__init.sql`, `V260129__create_versions_table.sql`)
- **현황**: 69개 마이그레이션. 스키마 변경은 반드시 신규 마이그레이션 파일로 추가합니다(`ddl-auto=validate`이므로 엔티티만 변경하면 기동 시 검증 실패).
- **벡터**: pgvector + Hibernate Vector로 벡터 컬럼을 지원합니다.

---

## 9. 빌드 · 실행 · 배포

### 로컬 실행
```bash
./gradlew bootRun          # 개발 실행
./gradlew build            # 빌드
./gradlew test             # 테스트 (Testcontainers PostgreSQL 필요)
```

### Docker
- `dockerfile`: 멀티 스테이지 빌드(Gradle JDK17 → temurin 17 JRE), 8080 노출.
  런타임 스테이지는 `JAVA_TOOL_OPTIONS=-Xmx4g -Xms2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/var/log/gc`
  를 기본값으로 둔다 — 스레드 상향에 따른 힙 부족·GC freeze 방지 및 OOM 시 힙 덤프 자동 수집 (FSIF-1415 포스트모템 조치).
- `dockerfile.postgres`: pgvector 포함 PostgreSQL 커스텀 이미지
- `docker-compose.yml`: 로컬에서 `springapp`(8080) + `db`(5432) 동시 구동
- 프로덕션 backend 컨테이너 로그는 `json-file` 로테이션(`max-size: 100m`, `max-file: 10` → 컨테이너당 약 1GB 상한)을
  각 노드 compose 에 적용해 장애 시 로그 폭주로 인한 디스크 고갈을 막는다. 권장값·절차는 `docs/backend-log-rotation.md` 참조 (FSIF-1455).

### CI/CD (`.github/workflows`)
- **build-and-push**: Git 태그 푸시 시 Docker 이미지 빌드·푸시
- **deploy-dev / deploy-qa / deploy-prod**: 수동 트리거(SSH 배포). prod는 다중 서버 병렬 배포

---

## 10. 외부 연동 요약

| 연동 | 용도 | 설정/근거 |
|------|------|-----------|
| 추론(VLM) 서버 | 화재 판정 | `service.inference.server.url` |
| AWS S3 | 이벤트/추론/HITL 이미지 저장 | `cloud.storage.s3.*` |
| AWS SES(SMTP) | 이메일 발송 | `SmtpConfig` |
| Firebase | 모바일/웹 푸시 | Firebase Admin SDK |
| Slack | 운영/화재 알림 | Webhook/봇 토큰 |
| GitHub Actions | 디바이스 업데이트 원격 실행 | `github.token` |
| Grafana/Prometheus | 디바이스 리소스 모니터링 | `grafana.*` |

---

## 관련 문서
- [api-reference.md](./api-reference.md) — 엔드포인트별 API 레퍼런스
- [e2e-testing.md](./e2e-testing.md) — 통합(E2E) 테스트 가이드
- [../README.md](../README.md) — 프로젝트 개요/시작 가이드
