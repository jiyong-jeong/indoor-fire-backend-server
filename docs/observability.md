# 관측성 (Observability)

> FSIF-1412 — 2026-06-23 prod_1·prod_2 동반 wedge 장애 포스트모템 후속.
> backend 에 JVM/Tomcat 레벨 메트릭을 확보해, 재발 시 연결 수용/스레드 계층의 최초 원인을
> 메트릭으로 규명할 수 있게 한다.

## 노출 엔드포인트

Spring Boot Actuator + Micrometer Prometheus 레지스트리를 통해 메트릭을 노출한다.

| 엔드포인트 | 용도 | 인증 |
|------------|------|------|
| `GET /actuator/prometheus` | Prometheus 텍스트 포맷 메트릭(JVM·Tomcat·HTTP 등) | 없음(내부망 한정) |
| `GET /actuator/health` | 헬스 체크(`status` 만, 상세 비노출) | 없음(내부망 한정) |

보안상 위 두 엔드포인트만 노출한다. `env`, `metrics`, `beans` 등 그 외 actuator 엔드포인트는
노출 집합에서 제외되어 호출 시 404 로 차단된다.

설정 위치: `src/main/resources/application.properties`

```properties
management.endpoints.web.exposure.include=health,prometheus
management.endpoint.health.show-details=never
server.tomcat.mbeanregistry.enabled=true
management.metrics.tags.application=${spring.application.name}
# actuator 는 애플리케이션(8080)과 분리된 management 포트(8081)로 노출한다.
management.server.port=8081
```

## 수집 지표

`/actuator/prometheus` 에 노출되는 주요 지표(접두 기준):

- **JVM**
  - `jvm_gc_*` — GC 횟수·소요 시간(`jvm_gc_pause_seconds_*`)
  - `jvm_memory_used_bytes`, `jvm_memory_max_bytes` — 힙/논힙 메모리(`area="heap"|"nonheap"`)
  - `jvm_threads_*`, `jvm_classes_*`
- **Tomcat**(`server.tomcat.mbeanregistry.enabled=true` 필요)
  - `tomcat_threads_busy_threads`, `tomcat_threads_current_threads`, `tomcat_threads_config_max_threads`
    — 스레드풀 busy/current/max. wedge 진단의 핵심 지표.
  - `tomcat_connections_current_connections`, `tomcat_connections_max_connections` — 활성/최대 연결 수
- **HikariCP**(커넥션풀, `spring-boot-starter-data-jpa` + actuator 로 자동 바인딩)
  - `hikaricp_connections_active`, `hikaricp_connections_max` — 활성/최대(풀=100) 커넥션. 풀 포화율 원천.
  - `hikaricp_connections_idle`, `hikaricp_connections_pending` — 유휴·대기 커넥션
- **HTTP**
  - `http_server_requests_seconds_*` — 엔드포인트별 처리 시간·카운트
- **애플리케이션 (FSIF-1456)**
  - `event_request_total` — 이벤트 생성(추론) 요청 수신 누적 건수. `EventCreationService.createEvent()`
    진입 시 증가하는 Micrometer 카운터(메터명 `event.request` → Prometheus `event_request_total`).
    `rate(event_request_total[5m])` 급락으로 처리량 장애를 탐지한다(장애 탐지 알람 ②).

모든 메트릭에는 `application="indoor_fire"` 태그가 부착되어 Prometheus 에서 노드/서비스 구분이 쉽다.

## 노출 범위·인증 정책

- 인증은 두지 않는다. `AuthInterceptor` 의 `excludePathPatterns` 에 `/actuator/**` 를 추가해
  JWT 강제 대상에서 제외했다(`config/security/SecurityConfig.java`).
- 대신 **내부망/보안그룹 레벨에서만 접근을 허용**하고, 외부(공인망)에는 노출하지 않는다.
- 메트릭은 애플리케이션 포트(8080)와 분리된 management 포트(`management.server.port=8081`)로 서빙한다.
  메인 서비스 포트(8080)에는 actuator 가 매핑되지 않으므로, 스크랩은 8081 로 향한다.

## 스크랩 (Prometheus / Thanos)

스크랩 타겟 설정(`prometheus.yml` 등)은 이 backend repo 가 아니라 별도 인프라 측에서 관리한다.
이 작업의 범위는 **backend 가 표준 Prometheus 포맷으로 메트릭을 노출**하는 것까지이며,
스크랩 주체·주기 등록은 인프라 작업으로 분리한다.

- 스크랩 경로: `http://<node>:8081/actuator/prometheus`
- 권장 스크랩 주기: 15~30s (인프라 측 결정)

## 지표 활용 — 수동 스케일아웃 기준

여기서 노출하는 앱 특화 지표(Tomcat busy/max, HikariCP active/max, 연결 수/max)는 포화의 **선행 신호**로
수동 증설(스케일아웃) 판단에 사용된다. 임계값·지속시간·판단 절차·증설 절차·PromQL 명세는
[manual-scaleout-criteria.md](./manual-scaleout-criteria.md)(FSIF-1458) 에 정의한다. 비율·임계 판단은
전부 Grafana/PromQL 에서 처리하며 backend 는 지표 노출까지만 책임진다.

## prod_1 · prod_2 적용

두 노드는 동일 도커 이미지로 배포되므로 본 변경(코드/설정)은 양쪽에 동일하게 반영된다.
환경별 on/off 토글은 두지 않는다(항상 노출).

## 장애 탐지 알람 연계 (FSIF-1456)

여기서 노출하는 지표(`tomcat_threads_*`, `event_request_total`)를 Grafana proxy 로 PromQL 폴링해
장애를 수 분 내 탐지하고 Slack 으로 알린다. 상세는 [장애 탐지 알람](outage-detection-alarms.md) 참조.
ELB 5XX 급증은 CloudWatch 소관이라 DevOps 로 이관한다(같은 문서의 가이드).

## 범위 외 (별도 인프라 작업)

- 외부 Prometheus/Thanos 스크랩 타겟 등록(요구사항 4)
- cAdvisor 컨테이너 메트릭 수집 복구(요구사항 6) — 이 repo 의 `docker-compose.yml` 에 cAdvisor
  정의가 없어 인프라 측에서 관리되며, 호스트 접근이 필요해 별도 작업으로 분리한다.
