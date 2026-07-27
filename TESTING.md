# 테스트 가이드

## 한 줄 실행

```bash
./gradlew test
```

이 명령 하나로 **전체 단위/E2E 테스트 실행 + JaCoCo 커버리지 리포트 생성**까지 수행된다.
별도의 인프라 준비 없이 동작하며, DB가 필요한 테스트는 Testcontainers 가 PostgreSQL 컨테이너를
자동으로 기동/종료한다. (Docker 데몬만 실행되어 있으면 된다.)

> 사전 조건: 로컬에 Docker 가 실행 중이어야 한다. (`docker ps` 로 확인)

## 커버리지 리포트

`./gradlew test` 실행 후 아래 경로에 리포트가 생성된다.

- HTML: `build/reports/jacoco/test/html/index.html`
- XML : `build/reports/jacoco/test/jacocoTestReport.xml`

부팅 클래스(`IndoorFireApplication`), `config/**`, `dto/**` 는 로직이 거의 없어 커버리지
측정 대상에서 제외했다 (`build.gradle` 의 `jacocoTestReport` 설정 참고).

커버리지만 다시 만들고 싶으면:

```bash
./gradlew jacocoTestReport
```

## 테스트 구성

| 계층 | 방식 | 위치 | 비고 |
|------|------|------|------|
| 유닛 (순수 로직) | JUnit5 + AssertJ | `util/**`, `database/types/**`, `service/report/ReportStatusCalculatorTest` | DB/스프링 컨텍스트 불필요 |
| 유닛 (서비스) | JUnit5 + Mockito | `service/client`, `service/device` | 리포지토리·외부 의존성은 mock |
| 리포지토리 | Testcontainers + 실제 PostgreSQL | `e2e/ClientRepositoryE2ETest` | 파생 쿼리 매핑 검증 |
| 컨트롤러/통합(E2E) | `BaseE2ETest` (SpringBootTest + MockMvc + Testcontainers + Flyway) | `e2e/**` | 인증 인터셉터~DB 전 구간 |

### Mock 정책

외부 연동(`EmailService`, `PrometheusClient`, S3, Firebase, Slack 등)은 모두 mock 으로 대체한다.
공통 의존성인 `EmailService` 는 `BaseE2ETest` 에서 `@MockBean` 으로 처리되며, 개별 테스트는
필요한 협력자만 추가로 `@MockBean`/`@Mock` 한다.

### Docker / docker-compose 와의 관계

운영 배포는 `docker-compose.yml` 의 `springapp` + `db(postgres)` 구성을 사용한다.
테스트의 DB 의존성은 동일한 PostgreSQL 이미지를 Testcontainers 가 테스트 수명주기에 맞춰
독립 컨테이너로 기동하므로, 로컬 개발 DB 를 오염시키지 않고 격리된 상태에서 실행된다.

## 특정 테스트만 실행

```bash
./gradlew test --tests "com.alchera.indoor_fire.service.client.ClientServiceTest"
./gradlew test --tests "*E2ETest"
```
