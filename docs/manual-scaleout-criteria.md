# 수동 스케일아웃 기준 (앱 특화 지표 중심)

> FSIF-1458 (R12) — 2026-06-23 prod_1·prod_2 동반 wedge 장애 재발 방지 실행 계획의 일부.
> readiness probe·rate limit 을 도입하지 않기로 한 결정에 따라, 포화 상황에서 "언제 증설(스케일아웃)
> 할지"의 판단이 사람에게 전적으로 의존한다. 명시적 기준이 없으면 재발 시 사후 대응이 되므로,
> **앱 특화 지표를 선행 신호로 삼아** 증설 판단 임계·지속시간·절차를 이 문서로 고정한다.
>
> 상세 배경: [재발 방지 실행 계획](https://alcherainc.atlassian.net/wiki/spaces/FD/pages/3596288097) ·
> [Postmortem 2026-06-23](./postmortem/postmortem-2026-06-23.md) · 관측성 구성: [observability.md](./observability.md)

## 0. 이 문서의 범위 (담당자 확정 사항)

FSIF-1458 코멘트에서 담당자(Matthew Jeong)가 확정한 방침에 따른다.

- **산출물**: 이 저장소의 `docs/` 기준 문서(본 문서) + HikariCP 노출 검증 E2E. **백엔드 코드 변경은 없다.**
  임계 판단(비율·지속시간)은 전부 Grafana/PromQL 에서 처리하며, backend 는 지표를 노출하는 역할까지만 진다.
- **임계 구조**: 앱 특화 지표별 **동등 임계**(1차 게이트/보조 구분 없이 각 지표가 독립적으로 증설 신호가 됨).
- **임계값 기준선**: R6(FSIF-1456)의 "busy/400 > 80% 지속" 탐지 임계를 **재사용**한다. R5 수집 데이터로
  캘리브레이션되기 전까지는 6-23 포화 형태에 근거한 **잠정값**이며, 담당자 승인 후 확정한다.
- **백엔드 영역 외**: 실제 Grafana 알람 생성·Prometheus 스크랩 타겟 등록·ALB/CloudWatch 지표는
  인프라(장준수, R3·R5) 소관이다. 본 문서는 그들에게 넘길 **지표명·임계·PromQL 명세**까지만 제공한다.

## 1. 4계층 지표 프레임

증설 판단은 아래 4계층으로 정리하되, **최종 기준은 앱 특화 계층을 중심으로** 확정한다. 리소스/부하/SLO
계층은 앱 특화 신호를 교차 검증·보강하는 보조 맥락으로 둔다.

| 계층 | 성격 | 대표 지표 | 이 티켓에서의 위치 |
|------|------|-----------|--------------------|
| **리소스** | 노드의 물리 자원 소진 | CPU·메모리(`node_*`, `jvm_memory_used_bytes`), GC(`jvm_gc_pause_seconds`) | 보조. 6-23 은 자원 고갈이 아니라 스레드 적체였으므로 선행 신호로 부적합 |
| **부하** | 유입 트래픽 규모 | RPS(`http_server_requests_seconds_count` 증가율), ALB `RequestCount`·`NewConnectionCount` | 보조. 급증 감지엔 유용하나 원인·병목 위치를 구분하지 못함 |
| **SLO** | 사용자 체감 결과 | 에러율(5XX), p95/p99 지연 | 후행. 장애가 이미 발생한 뒤 반응하므로 증설 트리거로는 늦음 |
| **앱 특화** | 실제 병목 위치를 드러냄 | **Tomcat busy/max**, **HikariCP active/max**, **Tomcat 연결 수/max** | **1차 기준.** 포화의 선행 신호 |

**왜 앱 특화가 선행 신호인가** — 6-23 근본 메커니즘은 `/cameras/image` 본문 수신(recv) 포화로
워커 스레드가 끊긴 연결에 묶여 **스레드풀이 고갈**된 것이다(CPU·메모리·의존성은 정상). 에러율(5XX)은
스레드풀이 완전히 마른 뒤에야 튀었고, 컨테이너는 그동안 `Up` 이었다. 즉 busy 스레드 사용률이
치솟는 구간이 5XX 폭증보다 앞선다 — 이 선행성이 증설 판단을 사후가 아닌 선제로 만드는 핵심이다.

## 2. 앱 특화 지표 후보 확정

R5 단계에서 수집이 개시되는(=`/actuator/prometheus` 에 이미 노출 중인) 메트릭만 대상으로 한다.
모든 지표는 management 포트 `:8081/actuator/prometheus` 에서 `application="indoor_fire"` 태그로 노출된다.

| # | 앱 특화 지표 | 원천 메트릭(Prometheus) | 상한 근거 | 선정 |
|---|--------------|--------------------------|-----------|------|
| A | **Tomcat busy 스레드 포화율** | `tomcat_threads_busy_threads` / `tomcat_threads_config_max_threads` | max=**400** (`server.tomcat.threads.max`) | ✅ |
| B | **HikariCP 커넥션풀 포화율** | `hikaricp_connections_active` / `hikaricp_connections_max` | pool=**100** (`spring.datasource.hikari.maximum-pool-size`) | ✅ |
| C | **Tomcat 연결 수 포화율** | `tomcat_connections_current_connections` / `tomcat_connections_max_connections` | max=**10000** (`server.tomcat.max-connections`) | ✅(보조 관측) |
| D | (보조) ALB NewConnectionCount·RPS 급증 | CloudWatch `NewConnectionCount` / ALB `RequestCount` | — | 백엔드 영역 외(§6) |

- **A (Tomcat busy/400)** 가 6-23 병목을 가장 직접적으로 대표한다(스레드풀 고갈이 직접 원인).
- **B (HikariCP active/100)** 는 DB 경합·느린 쿼리로 인한 포화를 잡는다. `config_max_threads=400` 대비
  풀이 100 이므로, DB 바운드 워크로드에서는 스레드보다 풀이 먼저 마를 수 있어 독립 신호로 둔다.
- **C (연결 수/10000)** 는 상한이 매우 높아(거의 안 닿음) 일반적으로는 여유가 있으나, 6-23 처럼
  끊긴 연결이 회수되지 않고 쌓이는 형태를 조기에 드러낼 수 있어 **보조 관측 지표**로 함께 둔다.

> **동등 임계 방침(담당자 확정):** A·B·C 를 1차/보조로 나누지 않고 **각 지표가 독립적으로** 임계·지속을
> 만족하면 증설 신호로 간주한다. "여러 지표 동시 충족"을 요구하지 않는다 — 어느 한 계층만 포화해도
> 장애로 번지기 때문이다.

## 3. 임계값 · 지속시간 · 판단 절차

### 3.1 임계값 (잠정 — 승인 대기)

R6(FSIF-1456)의 탐지 임계 **"사용률 > 80% 지속"** 을 재사용한다. R5 수집(7/13~7/17) 이후 percentile
기준선이 확보되면 캘리브레이션하되, 그 전까지는 6-23 포화 형태에 근거한 아래 잠정값을 사용하고
담당자 승인 후 확정한다.

| 지표 | 포화율 정의 | 증설 임계(잠정) | 지속시간 | 근거 |
|------|-------------|------------------|----------|------|
| A Tomcat busy | busy / 400 | **> 80%** | **5분 지속** | 6-23 스레드풀 고갈. R6 탐지 임계와 동일 티어(재사용) |
| B HikariCP active | active / 100 | **> 80%** | **5분 지속** | 풀 포화 = DB 경합 선행 신호 |
| C Tomcat 연결 수 | current / 10000 | **> 80%** | **5분 지속** | 상한이 높아 통상 미도달 — 도달 시 연결 적체 강신호 |

- **80%** 는 탐지(R6)와 증설(R12) 이 같은 티어를 공유한다는 담당자 확정에 따른다. 별도 상위 티어를
  얹지 않는다 — 80% 를 5분 지속하면 이미 증설 검토에 착수해야 하는 상태로 본다.
- **지속시간(5분)** 은 순간 버스트(스크레이프 1~2회)로 오탐하지 않기 위한 최소 조건이다. GC pause·배포
  롤링 등 일시적 스파이크를 걸러낸다.

> ⚠️ **잠정값 표기:** 위 임계·지속은 R5 기준선 확보 전 **제안값**이다. 담당자가 6-23 포화 형태 기반으로
> 잠정 승인 → R5 percentile 데이터로 재보정 → 확정하는 순서를 따른다(담당자 확정 방식).

### 3.2 판단 PromQL

비율·지속 판단은 **전부 Grafana/PromQL 에서** 처리한다(백엔드 코드 없음). 인프라 측(장준수)이 아래
표현식을 그대로 Grafana 알람 룰에 사용한다. 노드별 구분은 `instance`(또는 스크랩 `job`) 라벨로 한다.

```promql
# A. Tomcat busy 스레드 포화율 (%)
100 * tomcat_threads_busy_threads / tomcat_threads_config_max_threads

# B. HikariCP 커넥션풀 포화율 (%)  — pool 라벨(HikariPool-1)이 부착됨
100 * hikaricp_connections_active / hikaricp_connections_max

# C. Tomcat 연결 수 포화율 (%)
100 * tomcat_connections_current_connections / tomcat_connections_max_connections
```

지속 조건은 Grafana 알람의 `for: 5m` 또는 PromQL `_over_time` 로 표현한다. 예(A, 5분 지속):

```promql
# 5분 내내 80% 를 초과했는가 (min_over_time 이 80 을 넘으면 구간 전체가 초과)
min_over_time(
  (100 * tomcat_threads_busy_threads / tomcat_threads_config_max_threads)[5m:]
) > 80
```

> **주의(스크레이프 공백):** FSIF-1464 에서 확인됐듯 스크레이프가 통째로 실패하면 지표가 사라진다.
> 알람 룰은 `no data` 를 "정상"이 아니라 "알 수 없음"으로 다뤄야 한다(Grafana `No Data → Alerting/OK`
> 정책은 인프라 측에서 R6 알람과 정합되게 설정). 이 저장소 몫은 지표를 끊김 없이 노출하는 것까지다.

### 3.3 증설 판단 절차 (게이트)

```
[알람 발생: A/B/C 중 하나라도 80% 5분 지속]
        │
        ▼
1) 교차 확인 — 앱 특화 신호가 진짜 포화인가?
   · SLO 계층: 5XX·p99 지연이 함께 상승 중인가 (동반 상승 = 실부하)
   · 부하 계층: RPS·ALB NewConnectionCount 급증이 선행했는가 (유입 증가형)
   · 리소스 계층: CPU/메모리/GC 는 여유인가 (자원형이면 증설 아닌 튜닝 대상)
        │
        ▼
2) 원인 분기
   · A(busy) 단독 포화 + recv 지연  → 6-23 재현형(느린 업로드 적체). 증설 + §5 원인 device 점검
   · B(pool) 단독 포화             → DB 경합/느린 쿼리. 증설 전 슬로우쿼리 확인
   · 부하 급증 동반                 → 정상 트래픽 증가. 증설로 대응
        │
        ▼
3) 증설 결정 — 포화가 5분 이상 지속되고 자연 회복 조짐이 없으면 §4 수동 증설 착수
   (단발 스파이크·즉시 회복은 증설 보류, 기록만)
```

## 4. 수동 증설 절차 (ALB 타겟그룹 노드 추가)

배포 형태는 **ALB 뒤 고정 EC2 노드(prod_1·prod_2) SSH 배포**이며 오토스케일링이 없다(담당자 확정).
따라서 "수동 증설"은 **새 backend 노드를 기동해 ALB 타겟그룹에 등록**하는 것을 뜻한다.

> R13(FSIF-1461, 장준수)이 "알람 후 운영 대응 Runbook(증설·재시작·에스컬레이션)"을 소유한다. R12(본 문서)는
> **증설 절차 자체를 정의·소유**하고, R13 Runbook 은 이 절을 참조하는 형태로 분담한다(중복·상충 회피).

### 4.1 사전 조건

- 신규 EC2 노드(prod_3 등): prod_1/prod_2 와 동일 사양·보안그룹·서브넷.
- 동일 도커 이미지 접근 권한(ECR/레지스트리), `docker-compose.yml` + 노드 env.
- ALB 타겟그룹 등록·헬스체크 편집 권한(인프라 소관).

### 4.2 절차

1. **노드 준비** — 신규 EC2 에 Docker 설치, 레지스트리에서 최신 backend 이미지 pull.
2. **기동** — prod_1/prod_2 와 동일한 `docker-compose.yml`·env 로 컨테이너 기동
   (`docker compose up -d springapp`). 관측성 설정은 이미지에 포함되어 있어 `:8081/actuator/prometheus`
   가 자동 노출된다.
3. **로컬 헬스 확인** — `curl -f localhost:8080/...`(서비스), `curl -f localhost:8081/actuator/health`(관측성)
   가 정상 응답하는지 확인.
4. **ALB 타겟그룹 등록** — 신규 노드를 backend 타겟그룹에 추가(포트 8080). ALB 헬스체크가 `healthy`
   로 전환될 때까지 대기.
5. **스크랩 등록(인프라)** — Prometheus 스크랩 타겟에 `:8081` 추가(§6, 인프라 소관). 신규 노드 지표가
   Grafana 에 뜨는지 확인.
6. **부하 분산 확인** — busy/pool 포화율이 신규 노드로 분산되어 기존 노드 사용률이 임계 아래로
   내려오는지 확인.

### 4.3 롤백(증설 해제)

포화 해소·트래픽 정상화 후 노드를 줄이려면 역순으로: ① ALB 타겟그룹에서 노드 **draining**(진행 중
연결 정리 대기) → ② 컨테이너 정지 → ③ Prometheus 스크랩 타겟에서 제거.

## 5. 6-23 원인 device 점검(증설과 병행)

증설은 증상 완화이며, 6-23 진원은 **시연용 실시간 업로드 옵션이 켜진 채 방치된 device** 였다. A(busy)
단독 포화 + recv 지연 형태로 재현되면, 증설과 함께 아래를 병행한다.

- 실시간 이미지 업로드(`isCapturedImageUpload`) 옵션이 ON 인 device 를 조회해 시연 목적이 아닌
  방치분을 Off 처리(6-23 근본 조치와 동일).
- Tomcat access log 로 `/cameras/image` 분당 요청 수·출처 IP 를 확인(진원 정량화).

## 6. 처리 범위 구분 (요구사항 8)

| 항목 | 담당 | 이 저장소(backend)의 몫 |
|------|------|--------------------------|
| 앱 특화 지표 노출(tomcat_*, hikaricp_*) | **backend** | ✅ 이미 노출(FSIF-1412) + hikaricp 노출 E2E 회귀 고정(본 티켓) |
| 임계·지속·판단 절차·PromQL 명세 | **backend(문서)** | ✅ 본 문서 |
| 수동 증설 절차 정의 | **backend(문서)** | ✅ §4 |
| **Grafana 알람 생성** | 인프라(장준수, R3·R5) | ❌ 명세(§3)만 제공 |
| **Prometheus 스크랩 타겟 등록** | 인프라(R5) | ❌ 대상 경로(`:8081/actuator/prometheus`)만 제공 |
| **ALB NewConnectionCount·RPS·ELB_5XX** | 인프라(CloudWatch/ALB) | ❌ 저장소·Prometheus 밖. 지표명·임계 참조만 |
| ALB 타겟그룹 등록·헬스체크 편집 | 인프라 | ❌ 절차(§4)만 정의 |

**요약:** backend 는 (a) 지표를 표준 Prometheus 포맷으로 끊김 없이 노출하고, (b) 임계·절차·PromQL 을
문서로 명세하는 데까지 책임진다. 실제 알람 인스턴스 생성·스크랩 등록·ALB 조작은 인프라 영역이다.

## 7. Grafana 알람 명세 (인프라 인계용)

인프라 측(장준수)이 그대로 알람 룰로 옮길 수 있도록 명세만 제공한다(생성은 §6대로 인프라 소관).

| 알람 | PromQL(§3.2) | 조건 | 지속 | 심각도 | 액션 |
|------|--------------|------|------|--------|------|
| busy-threads-saturation | A | `> 80` | `for: 5m` | warning | §3.3 판단 → §4 증설 |
| hikari-pool-saturation | B | `> 80` | `for: 5m` | warning | §3.3 판단 → 슬로우쿼리 확인 → §4 |
| tomcat-connections-saturation | C | `> 80` | `for: 5m` | info | 연결 적체 관찰, §4 검토 |

- 라벨: 노드 구분은 `instance`/`job`, 알람에 `service="indoor_fire"`·`runbook` 링크(본 문서) 부착 권장.
- R6 탐지 알람과 임계(80%)를 공유하므로, 알람 이름/그룹을 R6 와 정합되게 배치해 중복 통지를 피한다.

## 8. 증설 절차 워크스루 (리허설 기록)

완료 기준의 "증설 절차 워크스루 1회"는 운영 리허설이므로, 실행 시 아래 체크리스트로 기록을 남긴다
(실 리허설은 인프라와 합동 수행). 절차(§4)의 유효성 검증이 목적이다.

- [ ] 신규 노드 기동 → `:8081/actuator/prometheus` 에 tomcat_*·hikaricp_* 노출 확인
- [ ] ALB 타겟그룹 등록 → 헬스체크 `healthy` 전환 확인
- [ ] Prometheus 스크랩 등록 → Grafana 에 신규 노드 지표 표시 확인
- [ ] 포화율 분산 확인(기존 노드 사용률 하락)
- [ ] 롤백(draining → 정지 → 스크랩 제거) 확인
- [ ] 소요 시간·이슈 기록 → 절차 보정 반영

> 리허설 결과는 이 절 하단에 일시·수행자·소요·발견 이슈로 append 한다.

## 9. 검증(백엔드 몫)

앱 특화 지표의 원천이 실제로 노출되는지는 E2E 로 고정한다.

- `src/test/java/com/alchera/indoor_fire/e2e/ActuatorMetricsE2ETest.java`
  - Tomcat 지표(`tomcat_threads_busy_threads`/`config_max_threads`) — 기존(FSIF-1412)
  - **HikariCP 지표(`hikaricp_connections_active`/`hikaricp_connections_max`) — 본 티켓 추가**
  - 실제 임베디드 Tomcat + Testcontainers Postgres(HikariCP 실 풀)로 스크랩 응답을 검증한다.
- 비율·임계·지속 판단 로직은 backend 에 두지 않는다(§0). 따라서 그에 대한 backend 단위 테스트는 없다.
