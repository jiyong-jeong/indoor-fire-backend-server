# Postmortem 2026-06-23 — 페이지 적용용 마스터 문서

> 출처: Jira FSIF-1415 / Confluence [Postmortem 2026-06-23_1](https://alcherainc.atlassian.net/wiki/spaces/FD/pages/3570991127/Postmortem+2026-06-23_1)
>
> 이 문서는 위 Confluence 페이지에 **그대로 반영(복사-붙여넣기)** 하기 위한 마스터 원본이다.
> 담당자(Matthew Jeong) 리뷰(#93729)에 따라 **페이지의 기존 표 형식(아래 행 구조)을 그대로 유지**하며,
> 페이지의 각 항목 중 이번 분석과 상충하거나 잘못된 부분은 우리 분석 결과로 **수정/대체(supersede)** 했다.
>
> **이번 분석으로 갱신된 핵심:** 기존 페이지가 "17:01 최초 트리거는 계측 공백으로 규명 불가",
> "client(AI-Box) = 피해자, 재시도 폭풍은 반증" 으로 남겨 둔 부분을, 6/23 이후 추가한 구간별 타이밍
> 로그로 재현·관측한 결과 **`/cameras/image` 요청 본문 수신(recv) 단계 포화** 가 직접 메커니즘이고,
> 그 근본 원인이 **시연용 실시간 업로드 옵션이 켜진 채 방치된 20여 device 의 상시 대량 업로드** 임을
> 규명해 대체했다. 조치 최종값은 docker-compose override 가 아니라 **기본 서비스 default 환경변수**로 적용했다.

---

## 페이지 반영용 표 (기존 행 구조 유지)

| **Date** | 2026-06-23 약 17:01 ~ 18:18 KST (근본원인·조치 분석은 6/23 이후 재현 관측 포함) |
| --- | --- |
| **Authors** | 정지용 (Matthew Jeong) |
| **용어 (Terminology)** | **client = AI-Box** — 현장 엣지 장비이자 backend 업로드 주체. 본 문서의 연결·업로드 주체는 모두 AI-Box다. **카메라** — AI-Box에 연결된 영상 소스. backend 로그 `cameraId`로만 식별되며 네트워크 client가 아니다. **`/cameras/image`** — RTSP 경로에서 실시간 캡처된 이미지를 업로드하는 API. device 의 실시간 이미지 업로드 옵션(본래 **시연용**)이 켜지면 해당 device 의 **모든 카메라**가 수초마다 이미지를 지속 업로드한다(비용이 큰 동작). |
| **Summary** | indoor-fire-backend(Spring Boot, 임베디드 Tomcat)의 **이중화 두 노드(prod_1** `192.0.2.19`**, prod_2** `192.0.2.200`**)가 동일 시각에 동반으로 요청 처리를 중단.** 단일 노드 장애가 아니어서 LB 페일오버로 가려지지 않았고, 백오피스의 백엔드 API 호출이 어느 노드로 가든 실패해 "페이지는 뜨는데 내부 리소스가 안 옴" 증상과 정확히 일치. **인프라/호스트 장애도, 백엔드 의존성(RDS·추론 서버) 장애도 아님** — 순수 연결/스레드 적체. 실제 메커니즘은 **`/cameras/image` 업로드 본문 수신(recv) 단계의 포화에 의한 공통원인(common-mode) 장애**로, 양 노드의 연결/스레드가 동시 포화되고 prod_1은 17:44 SYN flooding으로 완전 wedge. **AI-Box 자체는 재시도/연결 폭풍의 가해자가 아니다**(모니터링 교차검증으로 확인) — 다만 backend 로 흘러든 **대량 업로드의 출처는 시연용 옵션이 켜진 채 방치된 20여 device** 였음이 이번 분석으로 규명됨. |
| **Timeline** | **17:00 (08:00)** — 정상 (prod_1 55 / prod_2 58) · **17:01 (08:01)** — 1차 붕괴 시작 (양 노드 동시, prod_1 12 / prod_2 22) · **17:02 ~ 17:11** — 양 노드 동시 먹통 (처리량 1~5/분) · **17:13 (08:13)** — 양 노드 자가 회복 (prod_1 63 / prod_2 71) · **17:21 ~ 17:37** — 정상 운영 · **17:38 (08:38)** — 2차 붕괴 시작 (양 노드 동시, prod_1 27 / prod_2 42) · **17:44 (08:44)** — prod_1 accept 큐 오버플로 → 커널 SYN flooding · **17:41 ~ 17:57** — 양 노드 동시 먹통 (처리량 1~3/분) · **17:58 ~ 18:17** — prod_1 완전 정지(HTTP 000, 완전 wedge), prod_2 저하 지속(~0) · **18:14 (09:14)** — prod_1 전체 로그 백업 시작 *(재시작 아님)* · **18:16 (09:16)** — 연결 폭풍 종료 · **18:17:06 (09:17:06)** — prod_2 자가 복구 (36→62) · **18:17:50 (09:17:50)** — prod_1 수동 재시작(라이브 `StartedAt`) → 약 25초 후 복구 · **18:22 (09:22)** — prod_2 예방적 재시작 (이미 정상) · **(6/23 이후)** — 구간별 타이밍 로그(`hotfix/event-timing-logs`) 추가 후 동일 현상 재현·관측 → recv 병목 확정 |
| **Impact** | **사용자 증상:** 백오피스 페이지 자체는 로드되나, 페이지 내 리소스(백엔드 API 호출)가 실패. **영향 구간:** 약 17:01 ~ 18:18 KST, 두 차례 파동(17:01–17:12, 17:38–18:18)으로 단속적. 최악은 prod_1이 18:17:50 재시작까지 약 20분간 완전 무응답. **데이터/의존성 영향:** 없음. 추론 서버·RDS는 정상 응답 유지, OOM·디스크·CPU 고갈 아님(순수 연결/스레드 적체). |
| **Root Causes** | **직접 메커니즘 (타이밍 로그로 확정 · 기존 "규명 불가" 대체):** 6/23 이후 추가한 구간별 타이밍 로그(`RequestTimingFilter`/`RequestTimingContext`)로 동일 현상을 재현·관측한 결과, 시간 소모는 백엔드 코드가 아니라 **`/cameras/image` 요청 본문 수신(recv) 단계**에 집중. 대표 샘플 `total=24255ms recv=24219ms handler=36ms [read=1ms camera=3ms s3=32ms]` — 24초 전부가 recv(필터 시작~컨트롤러 진입, 멀티파트 본문 수신+인증 필터 체인)에서 소모되고 실제 핸들러 로직은 36ms. 동일 패턴 **5건**(recv 20~24초, handler 36~51ms). 같은 시간대 `/events`(동일 멀티파트 업로드)는 0.5초 내 정상 → 네트워크·클라이언트 전반이 아니라 **`/cameras/image` 고유 트래픽 특성** 문제. 구간 판정: **recv ~24초 = 병목(99.85%)**, handler 36ms(정상, └S3 32ms, └추론 ~450ms 모두 정상). **근본 원인 (기존 "17:01 트리거 규명 불가 / AI-Box 재시도 폭풍" 대체):** `/cameras/image` 는 device 의 실시간 이미지 업로드 옵션(본래 시연용)이 켜지면 해당 device 의 모든 카메라가 실시간 이미지를 지속 업로드한다. DB 점검 결과 **약 20여 개 이상의 device row** 에서 이 옵션이 ON 상태로 방치되어, 시연이 아닌 상황에서도 다수 카메라가 backend 로 상시 대량 전송. `/cameras/image` 를 호출하는 detection API 의 timeout 은 30초이며, 넓지 않은 네트워크 대역에서 모든 카메라 이미지를 수초마다 동시 전송 → 경합으로 전송 속도 저하 → detection API 가 30초 timeout 으로 연결을 끊음 → backend 는 끊긴 연결을 `connection-timeout` 옵션값(**10분**) 동안 워커 스레드 점유 상태로 유지 → **threadpool 고갈 → 서비스 다운**. **client(AI-Box) = 피해자(유지):** 모니터링 Prometheus(158개 node-exporter) 교차검증 — AI-Box `up` 평탄, 아웃연결율·TCP 재전송 평탄 → AI-Box 측 재시도/연결 폭풍은 반증. 단 backend 로 유입된 대량 업로드의 **출처는 방치된 시연용 옵션** 이라는 점이 이번 분석으로 추가 규명됨(증상이 아니라 진원). **증폭 요인(설정/구현):** `connection-timeout=600000`(10분) = 끊긴 연결을 워커 스레드에 최대 10분 묶음(직접 증폭기) · `multipart.max-file-size=10GB`(사실상 무제한) · `CameraController.java:178 readAllBytes()` 본문 전량 메모리 적재 · 작은 `accept-count`(기본 100) → 버스트에 오버플로(prod_1 17:44 SYN flooding) · **Docker Healthcheck 미설정**(`restart: always`만) → `Up` 유지되는 wedge 자동복구 불가. |
| **Resolution** | **즉시 복구:** **18:17:50 prod_1** 전체 로그 백업(18:14 시작) → `docker compose restart springapp` → ~25초 후 정상. **18:22 prod_2** 로그 백업 → 예방적 재시작(18:17 자가복구 상태). prod_2 자가복구(18:17:06)는 prod_1 재시작(18:17:50)보다 44초 선행 → 연결 폭풍 18:16 종료에 따른 자가 회복(상호 무관). **근본 조치 (적용 완료):** ① 방치된 시연용 실시간 이미지 업로드 옵션 device 를 **모두 Off** 처리해 상시 대량 업로드 제거. ② 아래 Tomcat/멀티파트/GC 한도를 **docker-compose override 가 아니라 기본 서비스 default 환경변수(`application.properties` + 런타임 이미지 `JAVA_TOOL_OPTIONS`)** 로 고정 적용 — 노드별 override 없이 기본값만으로 안전 동작. 적용 후 서비스 안정화 확인. |
| **Detection** | **탐지 경로:** 사용자 증상 보고 후 호스트/ALB/백엔드 로그 다중 교차검증으로 사후 확정. 자동 알람으로 즉시 탐지되지 않음. **탐지 사각지대:** 장애 중에도 컨테이너는 `Up`, 백엔드 target 5XX는 0이라 단순 컨테이너 감시·target 에러 감시로는 탐지 불가. 실질 먹통은 처리량(`[EVENT_REQUEST]`/분) 붕괴와 ALB ELB_5XX/NewConnectionCount 폭증으로만 식별 가능. **후속 보강:** 6/23 이후 구간별 타이밍 로그를 추가해 recv/handler 분리 관측이 가능해짐(재발 시 본문 수신 포화를 즉시 식별). |
| **Action Items** | **[완료·적용] 조치값을 기본 서비스 default 환경변수로 고정** (docker-compose override 아님): `server.tomcat.connection-timeout` **600000(10분) → 60s** (느린·끊긴 업로드 빨리 회수, recv 24초 관측 → 60s면 정상 통과·비정상 컷) · `spring.mvc.async.request-timeout` **30s → 60s** · `server.tomcat.threads.max` **200 → 400** · `server.tomcat.threads.min-spare` **신규 20** · `server.tomcat.accept-count` **100 → 200**(SYN flood 큐 오버플로 완화) · `server.tomcat.max-connections` **8192 → 10000** · `spring.servlet.multipart.max-file-size` **10GB → 20MB**(이미지 실측 <2MB) · `max-request-size` **10GB → 25MB** · `server.tomcat.max-http-form-post-size` **→ 25MB** · `JAVA_TOOL_OPTIONS=-Xmx4g -Xms2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/var/log/gc`(단일 병합값, 런타임 이미지 default · 스레드 상향 전제로 힙 정상화 + OOM 시 힙 덤프 자동 수집). **[완료·적용] 근본 원인 제거** — 방치된 시연용 실시간 업로드 옵션 device 전체 Off. **[완료/배포] 자동복구 안전망 health-watchdog** — `localhost:8080` 헬스 300초 주기 점검, 000/timeout 연속 3회 시 `docker compose restart`+알림(401 등 정상응답엔 미동작). **[필수·근본] backend 관측성 확보** — JVM/Tomcat 스레드풀·GC·연결 지표 수집(`actuator`+`micrometer-registry-prometheus` → `/actuator/prometheus`). **[모니터링] 알람 강화** — 처리량 급락·헬스 실패·ALB ELB_5XX·NewConnectionCount 급증 기반(컨테이너 `Up` 여부 아님). **[잔여 권고]** ① 시연 종료 후 device 실시간 업로드 옵션을 해제하는 **운영 프로세스 정립**(재발 방지) ② `/cameras/image` 부하(빈도·동시성) 관리 ③ (선택) recv 를 "본문 수신"과 "인증 필터 체인"으로 분리 측정(보안 체인 직후 마킹 추가) ④ (확인 제안) `/cameras/image` 분당 요청 수를 access log 로 확인해 "고빈도 대량 업로드 → 수신 포화" 가설 정량 확정 ⑤ VPC Flow Log·ALB access log 활성화 ⑥ json-file 로그 로테이션(`max-size`/`max-file`). |

---

## 부록 A — 타이밍 로그 작업 내역 (브랜치 `hotfix/event-timing-logs`)

| 커밋 | 변경 | 내용 |
|------|------|------|
| `f2acf56` | `RequestTimingFilter` | 요청 단위 총 처리 시간 로그(본문 read·컨트롤러·응답 write 포함, DB 적재 없이 로그만) |
| `2a7770c` | `/cameras/image` 구간 로그 | `CAM_IMG_ENTER` / `CAM_IMG_READ` / `CAM_IMG_CAMERA` / `CAM_IMG_S3` / `CAM_IMG_DEMO_HITL` |
| `678b5a7` | `RequestTimingContext` | 구간별 소요 시간을 요청 종료 시 한 줄(total / recv / handler / read·camera·s3·demoHitl)로 통합 출력 |

## 부록 B — 조치 환경변수 값·근거 (기본 서비스 default)

| 설정 | 기존 | 적용값(default) | 이유 |
|------|------|------|------|
| `JAVA_TOOL_OPTIONS` (-Xmx/-Xms/HeapDump) | (-Xmx 미설정 → ~1.9GB) | `-Xmx4g -Xms2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/var/log/gc` | 스레드↑ 시 동시 이미지 버퍼 증가 → 힙 부족·GC freeze 방지. 스레드 상향의 전제. OOM 시 힙 덤프 자동 수집 |
| `server.tomcat.threads.max` | 200 | 400 | 본문 수신에 묶이는 스레드가 많으므로 동시 처리 여력 2배 |
| `server.tomcat.threads.min-spare` | 10 | 20 | 버스트 시 스레드 생성 지연 완화 |
| `server.tomcat.accept-count` | 100 | 200 | 6/23 wedge 의 SYN flood(큐 오버플로) 완화 |
| `server.tomcat.max-connections` | 8192 | 10000 | 동시 연결 수용 여유 |
| `server.tomcat.connection-timeout` | 10분(600000) | 60s | 느린·끊긴 업로드를 빨리 회수해 스레드 반환(recv 24초 관측 → 60s면 정상은 통과·비정상은 컷) |
| `spring.mvc.async.request-timeout` | 30s | 60s | 비동기 처리 경로의 느린 요청을 connection-timeout 과 정합 |
| `spring.servlet.multipart.max-file-size` | 10GB | 20MB | 이미지 실측 <2MB. 무제한 허용은 힙·스레드 점유 무한정 키움 |
| `spring.servlet.multipart.max-request-size` | 10GB | 25MB | 멀티파트 요청 상한 축소로 메모리 폭주 방지 |
| `server.tomcat.max-http-form-post-size` | 50MB | 25MB | 멀티파트 상한과 정합 |

> **`JAVA_TOOL_OPTIONS` 단일 값 병합 확정:** 기존 항목과 신규 `-Xmx/-Xms` 를 별도로 두지 않고 위
> 단일 값으로 병합해 런타임 이미지에 default 로 고정한다.
