# FireScout 3.0 백엔드 — API 레퍼런스

전체 엔드포인트 목록과 인증·요청·응답 요약입니다. 시스템 구조와 처리 흐름은 [architecture.md](./architecture.md)를 참고하세요.
실행 중인 서버에서는 Swagger UI(`/api/doc`)로 스키마와 예시를 확인할 수 있습니다.

> 본 문서는 소스 코드 분석을 기반으로 작성되었습니다. 최종 갱신: 2026-06-23

## 공통 사항

- **베이스 경로 없음**: 전역 context-path/prefix가 없으므로 아래 경로가 곧 실제 호출 경로입니다.
- **인증**: 대부분의 엔드포인트는 `Authorization: Bearer <JWT>` 헤더가 필요합니다.
  - 인증 제외: `POST /login`, `GET /clients/check`, `GET /alchera-health`, Swagger 경로
  - `/admin/**`은 JWT + **관리자 클라이언트 권한**이 추가로 필요합니다.
  - 디바이스(AI Box) 호출(`/devices/config`, `/events` 등)은 디바이스 토큰을 사용합니다.
- **이미지/파일 업로드**는 `multipart/form-data`로 전송합니다.

### 공통 응답 코드

응답 본문은 `BaseResponseEnumCode`의 `code`를 포함합니다.

| 코드 | HTTP | 의미 |
|------|------|------|
| `SUCCESS` (0) | 200 | 성공 |
| `CODE_01` | 400 | 잘못된 요청(검증 실패, 중복 등) |
| `CODE_02` | 401 | 권한 없음(관리자 권한 필요) |
| `CODE_03` | 401 | 토큰 오류(만료/위조) — 재로그인 필요 |
| `CODE_04` | 401 | 로그인 실패(자격증명 확인) |
| `CODE_05` | 403 | 금지됨(Forbidden) |
| `CODE_06` | 404 | 찾을 수 없음 |
| `CODE_07` | 404 | 요청 리소스 없음 |
| `CODE_08` | 404 | 알림 없음 |
| `CODE_09` | 500 | 서버 내부 오류 |
| `CODE_10` | 500 | 요청 처리 실패 |
| `CODE_11` | 503 | 서비스 사용 불가 |
| `CODE_12` | 409 | 세션 충돌(다른 기기 로그인) |
| `CODE_13` | 409 | 이벤트 간격이 너무 짧음 |

`GlobalExceptionHandler`는 에러 시 `{ code, message, version }` 형태로 응답합니다.

---

## 1. 인증 / 사용자 (External)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 | 주요 응답 |
|--------|------|:----:|------|-----------|-----------|
| POST | `/login` | ✗ | 로그인 | `clientName`, `loginId`, `password` | JWT 토큰 |
| GET | `/clients/check` | ✗ | 클라이언트 존재 확인 | `name`(query) | `isExist` |
| GET | `/alchera-health` | ✗ | 헬스 체크 | — | 상태 |
| GET | `/clients` | ✓ | 현재 클라이언트 정보 | (토큰의 clientId) | Client 정보 |
| GET | `/users/profile` | ✓ | 내 프로필 | (토큰의 userId) | User 정보 |
| GET | `/users` | ✓ | 클라이언트 내 사용자 목록 | `page`, `size` | User 페이지 |
| PUT | `/users/password` | ✓ | 비밀번호 변경 | `currentPassword`, `newPassword` | 변경 결과 |
| GET | `/accounts/config` | ✓ | 디바이스(계정) 설정 조회 | (토큰의 deviceId) | Device 설정 |

---

## 2. 카메라 (External)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 | 주요 응답 |
|--------|------|:----:|------|-----------|-----------|
| GET | `/cameras/{id}` | ✓ | 카메라 상세 | path `id` | Camera 정보 |
| GET | `/cameras` | ✓ | 카메라 목록 | `page`, `size`, `accountId`(=deviceId), `sortBy`, `sortDirection` | Camera 페이지 |
| POST | `/cameras/image` | ✓ | 카메라 이미지 업로드 | (multipart) `uploadInfo.cameraId`, `image` | 이미지 경로 |

---

## 3. 디바이스 (External, AI Box)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 | 주요 응답 |
|--------|------|:----:|------|-----------|-----------|
| GET | `/devices/config` | ✓(디바이스) | 디바이스 동기화 설정 조회 | (토큰의 deviceId) | device + cameras(`uuid`, `rtsp_url`, `type`, `is_inference`) |
| POST | `/devices/config` | ✓(디바이스) | config 보고(heartbeat) | `cameras: [{cameraId: processedTime}]` | device + cameras |

`POST /devices/config`는 heartbeat 역할을 하며 `connectionStatus`를 CONNECTED로 복구합니다.

> 카메라 감지 토글(`cameraIsInference`)이 off 인 카메라는 `GET /devices/config` 응답의 `cameras` 목록에서 **제외**됩니다(서버측 필터링). AI Box 가 이 변경된 목록을 반영한 뒤에는 해당 카메라의 스트림/추론을 수신하지 않으므로 이벤트·추론 이력이 더 이상 쌓이지 않습니다. 다만 AI Box 가 반영하기 전(sync gap) 동안에는 아래 **서버측 게이트** 문단대로 이벤트만 차단되고 `inferenceLog`(추론 이력)는 관측용으로 계속 저장됩니다. 응답에 남는 카메라는 항상 `is_inference: "true"` 입니다. (FSIF-1469)
>
> **서버측 게이트(최종 방어선):** AI Box 가 동기화 제외를 반영하기 전(sync gap)이라도 off 카메라가 `POST /events` 를 보내면 서버가 이벤트·푸시·Slack 알람을 생성하지 않습니다(`EventCreationService.shouldCreateEvent` 에서 차단). `inferenceLog` 는 관측용으로 계속 저장됩니다. 단, `POST /events/cameras/{id}`(수동 이벤트 생성)와 `POST /internal/events/hitl`(HITL 승격)은 사람이 명시적으로 트리거하는 경로이므로 의도적으로 게이트 대상이 아닙니다. (FSIF-1469)
>
> **stale 자동 비활성화 예외:** off 카메라는 동기화 제외로 `lastProcessedAt` 갱신이 의도적으로 멈추므로, `CameraSchedulerService` 의 stale(기본 1440분) 자동 비활성화 대상에서 제외됩니다. 즉 의도적으로 끈 카메라가 24시간 뒤 장애 카메라(`status=false`)로 오분류되지 않습니다. 방어는 전 경로에 적용됩니다 — DB 조회 경로(`findActiveCamerasWithStaleProcessedTime`)·개별 갱신 경로(`deactivateSingleCamera`)에 더해, **운영 규모(노드당 카메라 >50)에서 실제로 타는 배치 경로**(`CameraBatchUpdateService`)의 status=false SQL 도 `is_inference = true` 로 게이트합니다. 추가로 토글을 off 로 바꾸는 시점에 메모리 캐시(`lastProcessedAt`)에서 해당 카메라를 제거해 동결 항목 자체가 생기지 않게 합니다. (FSIF-1469)
>
> **감지 복구 지연:** off→on 으로 다시 켜면 AI Box 가 변경된 동기화 목록을 받는 다음 `GET /devices/config` 주기(periodic_sync)만큼 실제 감지 재개가 지연될 수 있습니다. (FSIF-1469)

---

## 4. 이벤트 (External / Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 | 주요 응답 |
|--------|------|:----:|------|-----------|-----------|
| POST | `/events` | ✓ | 이벤트 생성(추론 파이프라인) | (multipart) `eventInfo`(JSON: `cameraId`, `sendNotification`, `byPassInference`, `inferenceLoggingData`), `image` | 이벤트 + 추론 결과 |
| POST | `/events/cameras/{id}` | ✓ | 특정 카메라 현재 이미지로 이벤트 생성 | path `id` | 이벤트 결과 |
| GET | `/events/{id}` | ✓ | 이벤트 상세(Base64 이미지) | path `id` | Event 상세 |
| GET | `/events/alert/{id}` | ✓ | 이벤트 알림용 단순 조회 | path `id` | 알림 정보 |
| GET | `/events` | ✓ | 이벤트 목록 | `page`, `size` | Event 페이지 (`isDemoMode` 포함) |
| POST | `/internal/events/hitl` | (내부) | HITL 검수 결과로 이벤트 생성 | (multipart) `eventInfo`(`hitlId`, `sendNotification`), `image` | 이벤트 결과 |

`eventInfo.inferenceLoggingData`에는 AI Box 신뢰도(fire/smoke/person/plate), 검출 박스(Detection 배열), 단계별 타임스탬프(capture/queue/inference/anonymization 등)가 포함됩니다.
커미셔닝 모드 이벤트는 `GET /events/{id}` 조회에서 제외됩니다.

시연(데모) 중 발생한 이벤트는 `event.is_demo_mode` 로 구분됩니다. 이 값은 이벤트 생성 시점의
**클라이언트 AND 카메라** 데모 모드 스냅샷이며, `POST /events`·`POST /events/cameras/{id}` 경로에서만
기록됩니다(HITL 경로는 항상 `false`). 데모 이벤트는 `GET /events` 목록에서 제외되지 않고
`isDemoMode` 필드로 내려가며, 주간 리포트 집계에서는 커미셔닝 이벤트와 함께 제외됩니다.

---

## 5. 알림 (External)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| POST | `/notification/register` | ✓ | FCM 토큰 등록/갱신 | `tokenId`(opt), `userId`, `token`, `deviceType`(WEB/ANDROID/IOS) |
| POST | `/notification/push` | ✓ | 특정 토큰 푸시 | `token`, `title`, `body`, `deviceType` |
| POST | `/notification/push-by-user` | ✓ | 사용자 단위 푸시 | `userId`, `title`, `body` |
| POST | `/notification/push-by-client` | ✓ | 클라이언트 단위 푸시 | `clientId`, `title`, `body` |
| POST | `/notification/push-all` | ✓ | 전체 푸시 | `title`, `body` |

| 메서드 | 경로 | 인증 | 용도 |
|--------|------|:----:|------|
| POST | `/monitoring` | ✓ | 모니터링 데이터 수신 |

---

## 6. 관리자 — 사용자/계정 (Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| GET | `/admin/users` | ✓Admin | 사용자 목록 | `clientId`, `page`, `size` |
| GET | `/admin/users/{id}` | ✓Admin | 사용자 상세 | path `id` |
| GET | `/admin/users/check` | ✓Admin | loginId 중복 확인 | `loginId` |
| POST | `/admin/users` | ✓Admin | 사용자 생성 | `clientId`, `loginId`, `name`, `email`, `phone`, `role`, `isActive` |
| PUT | `/admin/users` | ✓Admin | 사용자 수정 | `id`, 수정 필드 |
| DELETE | `/admin/users/{id}` | ✓Admin | 사용자 삭제 | path `id` |
| DELETE | `/admin/users/batch` | ✓Admin | 사용자 일괄 삭제 | `userIds[]` |
| POST | `/admin/users/temp-password` | ✓Admin | 임시 비밀번호 발급 | `userId` |
| GET | `/admin/accounts` | ✓Admin | 계정(디바이스) 목록 | `clientId`, `page`, `size` |
| POST | `/admin/accounts` | ✓Admin | 계정 생성 | `clientId`, `name`, `description` |
| POST | `/admin/accounts/token` | ✓Admin | 디바이스 토큰 발급 | `accountId`(=deviceId) |
| PUT | `/admin/accounts` | ✓Admin | 계정 수정 | `accountId`, 필드 |
| DELETE | `/admin/accounts/{id}` | ✓Admin | 계정 삭제 | path `id` |

---

## 7. 관리자 — 클라이언트 (Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| POST | `/admin/clients` | ✓Admin | 클라이언트 생성 | `zipCode`, `address`, `description`, `customerType` |
| PUT | `/admin/clients` | ✓Admin | 클라이언트 수정 | `id`, 필드 |
| GET | `/admin/clients` | ✓Admin | 클라이언트 목록 | `page`, `size` |
| GET | `/admin/clients/{id}` | ✓Admin | 클라이언트 상세 | path `id` |
| GET | `/admin/clients/address/check` | ✓Admin | 주소 중복 확인 | `address` |
| GET | `/admin/clients/search/{keyword}` | ✓Admin | 클라이언트 검색 | path `keyword` |
| DELETE | `/admin/clients/{id}` | ✓Admin | 클라이언트 삭제 | path `id` |
| DELETE | `/admin/clients/batch` | ✓Admin | 일괄 삭제 | `clientIds[]` |
| PUT | `/admin/clients/demo-mode` | ✓Admin | 데모 모드 설정 | `clientId`, `isDemoMode` |
| GET | `/admin/clients/{id}/demo-mode` | ✓Admin | 데모 모드 조회 | path `id` |

---

## 8. 관리자 — 디바이스 (Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| GET | `/admin/devices` | ✓Admin | 디바이스 목록 | `clientId`, `page`, `size` |
| GET | `/admin/devices/{id}` | ✓Admin | 디바이스 상세 | path `id` |
| POST | `/admin/devices` | ✓Admin | 디바이스 생성 | `clientId`, `name`, 임계값 등 |
| POST | `/admin/devices/token` | ✓Admin | 디바이스 토큰 발급 | `deviceId` |
| PUT | `/admin/devices` | ✓Admin | 디바이스 수정 | `id`, 필드 |
| DELETE | `/admin/devices/{id}` | ✓Admin | 디바이스 삭제 | path `id` |
| DELETE | `/admin/devices/batch` | ✓Admin | 일괄 삭제 | `deviceIds[]` |
| POST | `/admin/devices/update-trigger` | ✓Admin | 디바이스 업데이트 트리거(GitHub Actions) | 대상 디바이스 정보 |

---

## 9. 관리자 — 카메라 (Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| POST | `/admin/cameras` | ✓Admin | 카메라 생성 | `clientId`, `name`, `streamingInfo`, `positionInfo`, `type`, `cameraIsInference` |
| PUT | `/admin/cameras` | ✓Admin | 카메라 수정 | `id`, `status`, `eventThreshold`, `deviceId`, `cameraIsInference` 등 |
| GET | `/admin/cameras` | ✓Admin | 카메라 목록 | `clientId`, `deviceId`, `page`, `size`, `sortBy` |
| GET | `/admin/cameras/{id}` | ✓Admin | 카메라 상세 | path `id` |
| GET | `/admin/cameras/search` | ✓Admin | 카메라 검색 | 검색 조건 |
| GET | `/admin/cameras/config/{id}` | ✓Admin | 디바이스별 RTSP 설정 | path `id`(deviceId) |
| GET | `/admin/cameras/capture/{id}` | ✓Admin | 카메라 캡처 이미지(Base64) | path `id` |
| GET | `/admin/cameras/live/{cameraId}` | ✓Admin | 실시간 이미지 | path `cameraId` |
| DELETE | `/admin/cameras/{id}` | ✓Admin | 카메라 삭제 | path `id` |
| DELETE | `/admin/cameras/batch` | ✓Admin | 일괄 삭제 | `cameraIds[]` |
| POST | `/admin/cameras/file/csv/validate` | ✓Admin | CSV 검증만 | (multipart) `file`, `clientId` |
| POST | `/admin/cameras/file/csv` | ✓Admin | CSV 대량 등록 | (multipart) `file`, `clientId` |
| PUT | `/admin/cameras/demo-mode` | ✓Admin | 카메라 데모 모드 설정 | `cameraId`, `isDemoMode` |
| GET | `/admin/cameras/demo-mode` | ✓Admin | 데모 모드 카메라 조회 | 조회 조건 |
| GET | `/admin/camera/threshold/history` | ✓Admin | Auto Threshold 변경 이력 목록 | `clientId`, `cameraId`, `changeSource`(AUTO/MANUAL), `from`, `to`, `page`, `size` |
| GET | `/admin/camera/threshold/daily-report/preview` | ✓Admin | 일일 상승 요약 미리보기(발송 없음) | `date`(미지정 시 전일 KST) |
| POST | `/admin/camera/threshold/daily-report/send` | ✓Admin | 일일 상승 요약 즉시 발송 | `date`(미지정 시 전일 KST) |

### Auto Threshold 이력 (FSIF-1478)

카메라의 `eventThreshold` 가 변경될 때마다 `auto_threshold_history` 테이블에 한 건씩 기록된다.

- **기록 대상**: 이벤트 발생에 따른 자동 조정(`AUTO`, `EventCreationService.adjustThresholdIfEnabled` → `CameraService.updateCameraThreshold`)과 관리자 수동 변경(`MANUAL`, `PUT /admin/cameras` → `CameraService.updateCamera`) 모두.
- **저장 항목**: 변경 전/후 값(`before_threshold`, `after_threshold`), 대상 카메라 식별 UUID(`camera_id`/`device_id`/`client_id`, 연결이 없으면 NULL 허용), 카메라 이름 스냅샷, 상한 도달 여부(`reached_max`), 변경 시각(`adjusted_at`).
- **상한(1.0) clamp (AUTO)**: 자동 조정은 이미 1.0 에 도달해 값이 실제로 바뀌지 않는 경우에도 이력을 남긴다.
- **수동 변경(MANUAL) 중복 방지**: BackOffice 가 PUT 에 현재 threshold 를 항상 실어 보내므로, 실제 값이 바뀔 때만 이력을 남긴다(같은 값 재전송은 기록하지 않음).
- **Slack 알람**: 자동 조정(AUTO)으로 값이 상한(1.0)에 **도달(상승)** 하는 순간에 `slack.webhook.monitoring.url` 로 알림을 보낸다(1.0 고착 후 반복 발화 없음, 수동으로 낮췄다가 다시 상승하면 재알람 / 수동 변경은 알림 없음).
- **저장 실패 격리**: 이력 저장은 `REQUIRES_NEW` 독립 트랜잭션에서 수행되어, 실패해도 호출측 threshold 변경 흐름을 막지 않는다(`UnexpectedRollbackException` 전파 없음).
- **보관**: 무기한 보관(retention/purge 정책 없음). 원본 카메라/디바이스/고객사가 삭제돼도 이력 행은 남으며 해당 FK 는 NULL 로 설정된다.

### Auto Threshold 데일리 요약 리포트 (FSIF-1496)

전일(KST) 동안 **AUTO(자동)로 상승**한 카메라를 집계해 매일 09:00(KST)에 Slack 으로 요약을 발송한다. MANUAL(관리자 수동 변경)은 제외한다 — 리포트 목적이 '자동 상승' 현황 파악이기 때문.

- **집계 대상**: `auto_threshold_history` 중 `change_source = AUTO` 이고 `after_threshold > before_threshold` 인 행. 대상 창은 KST `[D 00:00, D+1 00:00)` 을 UTC 로 환산(`KstTime`).
- **요약 구성**: 상승 카메라/횟수/고객사 수, 카메라별 상승폭 목록(상승폭 desc · 동률이면 상승횟수 desc · 최대 `MAX_LISTED_CAMERAS`=100건 표기, 초과 시 "…외 N대"), 상한 근접(≥0.9) 목록, 고객사별 카메라수. 타이틀에 환경 라벨(PROD/QA/DEV/LOCAL) 부착.
- **스케줄러**: `scheduler.auto-threshold-daily-report.enabled`(기본 `false`) / `scheduler.auto-threshold-daily-report.cron`(기본 `0 0 9 * * ?`, zone Asia/Seoul). ⚠️ **다중 노드 중복 발송 방지를 위해 운영 노드 1대에서만 `enabled=true`** 로 켠다(별도 DB 락 없음).
- **발송 채널(webhook)**: `slack.webhook.auto-threshold-daily-report.url`. 미지정 시 상한 도달 알림과 동일한 `slack.webhook.monitoring.url`(→ #monitoring-service)로 fallback. 전용 채널이 필요하면 `SLACK_WEBHOOK_AUTO_THRESHOLD_DAILY_REPORT_URL` 로 override.
- **운영자 API**: `GET .../daily-report/preview`(발송 없이 텍스트 검수) · `POST .../daily-report/send`(즉시 1회 발송). `date` 미지정 시 전일.

### CSV 대량 등록 형식

헤더 포함 CSV(콤마 구분). AI Box 이름(`A{우편번호}` 또는 `A{우편번호}-{순번}`)으로 디바이스를 매칭합니다.

```
aiBoxName,name,streamingUrl,description,building,floor,detail,ipAddress,port,networkUrl,resolution,frameRate,type
```

- 필수: `aiBoxName`, `name`, `streamingUrl`, `building`, `floor`, `detail`
- `streamingUrl`은 `rtsp://...` 형식, `type`은 `NORMAL|FISHEYE|DEWARPED_FISHEYE`(기본 NORMAL)
- 응답: `validRows`, `invalidRows`, `successfulCameras`, `totalRows`, `validCount`, `invalidCount`, `successCount`

---

## 10. 관리자 — 모니터링 / 리포트 (Internal)

| 메서드 | 경로 | 인증 | 용도 |
|--------|------|:----:|------|
| POST | `/admin/monitoring/report/trigger` | ✓Admin | 모니터링 리포트 수동 실행(전일) |
| POST | `/admin/monitoring/report/trigger-by-date` | ✓Admin | 특정 날짜 모니터링 리포트 (`date`) |
| GET | `/admin/monitoring/report/test` | ✓Admin | 리포트 임계값/스케줄 정보 |
| POST | `/admin/monitoring/slack/test` | ✓Admin | Slack 연결 테스트 |
| POST | `/admin/monitoring/slack/sample` | ✓Admin | 샘플 알림 전송 |
| GET | `/admin/monitoring/slack/config` | ✓Admin | Webhook 설정 확인 |
| POST | `/admin/monitoring/disconnected-cameras/notify/realtime` | ✓Admin | 끊긴 카메라 실시간 알림 |
| GET | `/admin/report/resource-status` | ✓Admin | 디바이스 리소스 상태(CPU/메모리/스토리지 등급) — `clientId`, `status` |
| GET | `/admin/report/prometheus-targets` | ✓Admin | Prometheus target 상태 — `health`, `linked` |
| GET | `/admin/report/weekly/preview/{clientId}` | ✓Admin | 주간 리포트 JSON 미리보기 — `startDate`, `endDate` |
| GET | `/admin/report/weekly/download/{clientId}` | ✓Admin | 주간 리포트 HTML 다운로드 |
| POST | `/admin/report/weekly/confirm/{clientId}` | ✓Admin | 등록 수신자에게 발송 |
| POST | `/admin/report/weekly/confirm/{clientId}/custom-recipients` | ✓Admin | 임의 수신자(`emails`)에게 발송 |
| POST | `/admin/report/weekly/confirm/all` | ✓Admin | 전체 고객사 일괄 발송 |
| GET | `/admin/report/weekly/history` | ✓Admin | 발송 이력 목록 — `clientId`, `status`, `triggerType`, `from`, `to`, `page` |
| GET | `/admin/report/weekly/history/{historyId}` | ✓Admin | 발송 이력 상세 |

---

## 11. 관리자 — 버전 (Internal)

| 메서드 | 경로 | 인증 | 용도 | 주요 요청 |
|--------|------|:----:|------|-----------|
| POST | `/admin/versions` | ✓Admin | 버전 생성 | `version`, `serviceTarget`, 임계값 |
| PUT | `/admin/versions` | ✓Admin | 버전 수정 | `id`, 필드 |
| GET | `/admin/versions` | ✓Admin | 버전 목록 | `serviceTarget`, `page`, `size` |
| GET | `/admin/versions/{id}` | ✓Admin | 버전 상세 | path `id` |
| GET | `/admin/versions/latest` | ✓Admin | 최신 버전 | `serviceTarget`(AI_BOX/DETECTION_API_SERVICE) |
| DELETE | `/admin/versions/{id}` | ✓Admin | 버전 삭제 | path `id` |
| POST | `/admin/versions/check` | ✓Admin | 버전 체크 + Slack 알림(수동) | — |

---

## 12. 관리자 — Slack (Internal)

| 메서드 | 경로 | 인증 | 용도 |
|--------|------|:----:|------|
| POST | `/admin/slack/send` | ✓Admin | 기본 채널 메시지 |
| POST | `/admin/slack/send/{channel}` | ✓Admin | 특정 채널 메시지 |
| POST | `/admin/slack/error` | ✓Admin | 에러 알림 |
| POST | `/admin/slack/success` | ✓Admin | 성공 알림 |
| POST | `/admin/slack/rich` | ✓Admin | 리치(Attachment) 메시지 |
| GET | `/admin/slack/test` | ✓Admin | 연동 테스트 |
| POST | `/fire-alert` | (내부) | 화재 알림(일반) |
| POST | `/fire-alert-rich` | (내부) | 화재 알림(리치) |
| GET | `/fire-test` | (내부) | 화재 알림 테스트 |
| GET | `/admin/slack/test/ai-event` | ✓Admin | AI 감지 알림 테스트 |
| GET | `/admin/slack/test/hitl-event` | ✓Admin | HITL 감지 알림 테스트 |

---

## 관련 문서
- [architecture.md](./architecture.md) — 시스템 구조/도메인/흐름
- [e2e-testing.md](./e2e-testing.md) — 통합 테스트 가이드
