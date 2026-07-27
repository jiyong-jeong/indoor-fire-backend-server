# 시연 종료 체크리스트 (Demo Shutdown Checklist)

> 관련 이슈: [FSIF-1453](https://alcherainc.atlassian.net/browse/FSIF-1453) · 배경: 6/23 장애 근본 원인(시연용 실시간 업로드 옵션 ON 방치)의 재발 방지 (포스트모템 잔여 권고 ①)
> 상세 계획: [재발 방지 실행 계획](https://alcherainc.atlassian.net/wiki/spaces/FD/pages/3596288097)

시연(데모)이 끝나면 **시연에 사용한 모든 device 의 임시 옵션을 원복**해야 합니다.
특히 `실시간 업로드(is_captured_image_upload)` 옵션이 켜진 채 방치되면 불필요한 이미지 업로드가
지속되어 서버 부하·저장 비용이 누적됩니다. 아래 절차를 시연 종료 즉시 수행하세요.

## 1. 시연 종료 직후 (담당자)

- [ ] 시연에 사용한 device 목록을 확인한다.
- [ ] Backoffice **옵션 관리** 화면에서 각 device 의 다음 옵션을 시연 전 상태로 원복한다.
  - [ ] **실시간 업로드**(`is_captured_image_upload`) → OFF
  - [ ] 이미지 캡처 주기(`image_capture_interval`) → 원래 값
  - [ ] VLM/추론/익명화 우회(`is_vlm_bypass` / `is_inference_bypass` / `is_anonymization_bypass`) → 원래 값
- [ ] 원복 후 device 상세에서 옵션 값이 실제로 반영됐는지 재확인한다.

## 2. 자동 감사로 이중 확인 (일 1회)

시연 옵션 방치를 사람이 놓치더라도 **매일 09:00(KST) 자동 감사**가 이를 발각합니다.

- `DemoUploadAuditScheduler`가 매일 09:00(KST) 실행됩니다.
- 삭제되지 않은 전체 device 중 `실시간 업로드` 옵션이 **ON** 인 목록을 집계해 전용 Slack 채널로 알립니다.
  - 알림에는 device 의 **이름·설명**(+고객사·캡처 주기), 환경 라벨(**QA/PROD**), CS 실무자 멘션이 포함됩니다.
  - ON device 가 **0대여도 '이상 없음' 리포트를 매일 발송**하므로, 알림이 온다는 것 자체가 감사가 정상 동작 중이라는 증적입니다.

### 알림을 받은 CS 실무자 조치

- [ ] 알림에 나열된 device 가 **의도된 시연/운영**인지 확인한다.
- [ ] 방치된 옵션이면 Backoffice **옵션 관리**에서 해당 device 의 `실시간 업로드` 옵션을 **OFF** 로 변경한다. (Backoffice 신규 개발 불필요 — 기존 옵션 관리 기능 사용)
- [ ] 조치 후 다음 날 감사 알림에서 해당 device 가 목록에서 빠졌는지 확인한다.

## 3. 배포 릴리스 게이트

감사용 Slack webhook(`slack.webhook.url.audit`)은 이슈 제시 URL 이 기본값으로 커밋돼 있어 별도 주입 없이 동작합니다(다른 slack webhook 들과 동일 컨벤션). **QA/PROD 배포 시 아래를 확인**하세요.

- [ ] `slack.webhook.url.audit` 값이 비어 있지 않은지 확인했다. (기본값 URL 은 [FSIF-1453](https://alcherainc.atlassian.net/browse/FSIF-1453) 참고)
- [ ] 기동 로그에 `slack.webhook.url.audit is empty` ERROR 가 **없는지** 확인했다. (있으면 프로퍼티가 빈 값 → 감사 알림이 매일 조용히 skip 됨)

## 4. 운영 설정 참고

| 항목 | 값 / 키 |
|------|---------|
| 감사 실행 주기 | 매일 09:00 KST (`scheduler.demo-upload-audit.cron`) |
| 감사 on/off | `scheduler.demo-upload-audit.enabled` (기본 `true`) |
| 알림 Slack webhook | `slack.webhook.url.audit` (기본값=이슈 제시 URL 커밋, 다른 slack webhook 들과 동일 컨벤션 — 빈 값이면 기동 ERROR 로그·알림 skip) |
| CS 멘션 | `slack.webhook.audit.mention` (기본 `<!channel>`, usergroup 은 `<!subteam^ID>`) |
| 대상 환경 | QA·Prod 양쪽. 알림에 환경 라벨 표기 (`getEnvironmentFromUrl()`) |

> 구현 위치: `scheduler/DemoUploadAuditScheduler.java`, `service/device/DemoUploadAuditService.java`,
> `service/slack/SlackService.java`(`sendDemoUploadAuditAlert`). 아키텍처 문서: [architecture.md](./architecture.md#5-배치-스케줄러)
