# 추론 서버 호출 RestTemplate 타임아웃·커넥션 풀 (FSIF-1451)

## 배경

추론 서버를 호출하는 `RestTemplate` 이 타임아웃 무제한·커넥션 풀 없음(`new RestTemplate()`)
상태여서, 외부(추론 서버) 응답이 지연되면 Tomcat 워커 스레드가 반환되지 못하고 고갈되는
위험이 있었다. 외부 지연이 곧바로 백엔드 전체의 요청 처리 불능으로 번지는 구조다.

## 조치

추론 호출 전용 RestTemplate 빈 `inferenceRestTemplate` 을 분리하고, Apache HttpComponents
(client5) 기반 `HttpComponentsClientHttpRequestFactory` 를 적용했다.

- **connect 타임아웃**: 5s (소켓 연결 수립 제한)
- **read(socket/response) 타임아웃**: 30s (응답 수신 제한 — 스레드 회수 상한)
- **connection-request 타임아웃**: connect 값과 동일 (풀 포화 시 무한 대기 방지)
- **커넥션 풀**: total 100 / route(호스트)당 50

> connect·socket(read) 타임아웃은 httpclient5 5.2 의 canonical 위치인
> `ConnectionConfig`(`PoolingHttpClientConnectionManager.setDefaultConnectionConfig`)로 적용한다.
> `RequestConfig.setConnectTimeout` 은 5.2 에서 deprecated 라 버전에 따라 무시될 수 있어 사용하지 않는다.
> `RequestConfig` 에는 요청 단위 `connectionRequestTimeout`·`responseTimeout` 만 남긴다.

기존 공용 `restTemplate` 빈은 정책 없이 그대로 두어 Slack·주간 리포트·모니터링 등
기존 소비자에 영향이 없도록 했다. 추론 서비스(`InferenceService`)만
`@Qualifier("inferenceRestTemplate")` 로 전용 빈을 주입받는다.

## 설정 (외부화)

값은 코드 기본값을 두되 `application.properties` 로 외부화했고, 모두 환경변수로
노드별 override 가 가능하다.

| 프로퍼티 | 환경변수 | 기본값 |
|---|---|---|
| `inference.rest.connect-timeout-ms` | `INFERENCE_REST_CONNECT_TIMEOUT_MS` | 5000 |
| `inference.rest.read-timeout-ms` | `INFERENCE_REST_READ_TIMEOUT_MS` | 30000 |
| `inference.rest.pool.max-total` | `INFERENCE_REST_POOL_MAX_TOTAL` | 100 |
| `inference.rest.pool.max-per-route` | `INFERENCE_REST_POOL_MAX_PER_ROUTE` | 50 |

## 검증

`RestTemplateConfigTest` 통합 테스트로 자동화했다.

- 지연 주입(server delay 10s) + read 타임아웃 1s 로 축소 재현 시, 20개 동시 호출이
  서버 지연(10s)이 아니라 타임아웃(1s) 시점에 모두 회수됨을 확인한다 → "지연 시 스레드가
  타임아웃 내 회수" 라는 완료 기준을 상시 회귀로 보장.
- **connect 타임아웃 적용 검증**: 라우팅되지 않는 예약 IP(RFC 5737 TEST-NET-1, `192.0.2.1`)로
  연결 시 connect 타임아웃(1s) 근처에서 `ResourceAccessException` 으로 끊기는지 확인한다 →
  connect 5s AC 가 `ConnectionConfig` 경로로 실제 적용됨을 회귀 고정(OS 기본 연결 대기 미발생).
- 전용 빈이 `HttpComponentsClientHttpRequestFactory`(풀 팩토리)를 사용함을 확인.

운영값(read 30s)으로 그대로 돌리면 테스트가 30초 걸리므로, 동일한 팩토리 빌더
(`RestTemplateConfig.buildPooledRestTemplate`)를 짧은 타임아웃으로 재현해 메커니즘을 검증한다.

## 향후 (별도 티켓)

공용 빈을 우회해 자체 `new RestTemplate()` 를 생성하는 나머지 호출부
(`PrometheusClient`, `MonitoringSlackNotificationService`, `MonitoringReportTestController`)와
Slack·리포트 호출의 타임아웃 정책은 read 30s 가 과할 수 있어 이번 범위에서 제외했다.
동일 유형의 외부 호출부로 정책을 확산할지는 별도 티켓에서 다룬다.
