# E2E 테스트 가이드

## 개요

이 프로젝트의 E2E(End-to-End) 테스트는 다음 조합으로 동작합니다:

- **DB**: Testcontainers Postgres 16 — JVM 단위로 한 번 띄우고 모든 테스트 클래스가 공유
- **HTTP**: `@SpringBootTest(RANDOM_PORT)` + `MockMvc`
- **외부 서비스**: `@MockBean` 으로 `EmailService` 등 mocking (실 메일 발송 차단)
- **인증**: 실제 `JwtUtil` 로 토큰을 발급해 헤더 주입 (interceptor 통과)
- **시드 데이터**: Flyway init 마이그레이션이 만든 `admin` client 위에 e2e-* prefix 의 테스트 client/user 를 매 테스트마다 생성

> 운영 DB 와 동일한 Postgres 16 위에서 실제 Flyway 마이그레이션 + JPA + 인터셉터 + 컨트롤러를 통과시키므로 H2 호환 모드의 함정(예: `gen_random_uuid()`, ENUM, JPQL CAST) 이슈가 없습니다.

---

## 사전 요구사항

- **Docker** 가 로컬/CI 에서 실행 중일 것 (Testcontainers 가 컨테이너를 띄움)
- 그 외 별도 DB 셋업 불필요. `./gradlew test` 한 번으로 모든 게 돌아감

---

## 디렉터리 구조

```
src/test/
├── java/com/alchera/indoor_fire/
│   ├── e2e/
│   │   ├── PostgresTestContainer.java     # 싱글톤 Postgres 컨테이너
│   │   ├── BaseE2ETest.java               # 공통 abstract base
│   │   ├── AuthorizationE2ETest.java      # 인프라 sanity check
│   │   └── WeeklyReportHistoryE2ETest.java
│   └── IndoorFireApplicationTests.java    # 기본 contextLoads
└── resources/
    └── application-e2e.properties         # e2e 프로필 오버라이드
```

---

## 인프라 구성 요소

### 1) `PostgresTestContainer`
JVM 첫 로딩 시 한 번만 컨테이너를 띄우고, 모든 테스트 클래스가 같은 인스턴스를 공유합니다. `withReuse(false)` 로 깔끔히 종료되며, 컨테이너 재사용을 켜고 싶다면 toggle 가능합니다.

### 2) `application-e2e.properties`
- `spring.flyway.enabled=true` — 컨테이너 Postgres 에 실제 마이그레이션 적용
- `spring.jpa.hibernate.ddl-auto=validate`
- `spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=none` — 테스트 중 디스크에 스키마 SQL 생성 방지
- `scheduler.version-check.enabled=false` — 테스트 중 cron 스케줄러 OFF

> Datasource URL/username/password 는 `@DynamicPropertySource` 로 컨테이너에서 동적으로 주입됩니다. properties 파일에 datasource 섹션을 둘 필요 없음.

### 3) `BaseE2ETest`
모든 E2E 테스트 클래스가 상속하는 abstract class. 다음을 자동으로 제공합니다:

| 도구 | 용도 |
|---|---|
| `MockMvc mockMvc` | HTTP 호출 |
| `ObjectMapper objectMapper` | JSON 파싱 |
| `JwtUtil jwtUtil` | 토큰 발급 |
| `Repository`들 | DB 직접 검증 (`historyRepository`, `recipientRepository`, ...) |
| `JdbcTemplate jdbcTemplate` | TRUNCATE 등 raw SQL |
| `@MockBean EmailService emailService` | 메일 발송 mock |

### 자동 cleanup (`@BeforeEach`)
- `weekly_report_history*` 테이블 TRUNCATE
- `users.login_id LIKE 'e2e-%'` DELETE
- `client.name LIKE 'e2e-%'` DELETE

→ 각 테스트는 깨끗한 e2e 데이터 상태에서 시작됨. **단, `admin` client 와 다른 테스트가 만든 데이터는 보존**되므로 테스트 간 격리가 필요하면 fixture 는 매번 생성하고 e2e-* prefix 만 사용해야 합니다.

### 헬퍼 메서드
```java
Client testClient = createClient("client");           // e2e-client-XXXX 생성
User user = createUser(testClient, "foo@x.com");      // e2e-user-XXXX 생성, 위 client 소속
String token = tokenFor(user);                        // user 기반 JWT
String adminToken = adminToken();                     // admin client 의 e2e admin user 발급
String header = bearer(token);                        // "Bearer " + token
```

---

## 새 E2E 테스트 작성하기

### 템플릿
```java
package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MyFeatureE2ETest extends BaseE2ETest {

    private Client client;
    private User user;
    private String token;

    @BeforeEach
    void seed() {
        client = createClient("myfeature");
        user = createUser(client, "tester@x.com");
        token = adminToken();
    }

    @Test
    @DisplayName("유의미한 시나리오 한 줄")
    void scenario_does_thing() throws Exception {
        mockMvc.perform(post("/some/endpoint")
                .header("Authorization", bearer(token))
                .param("foo", "bar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.field").value("expected"));

        // DB 직접 검증
        assertThat(myRepository.findAll()).hasSize(1);
    }
}
```

### 작성 원칙
1. **HTTP 응답 + DB 상태 둘 다 검증** — 200 응답이 와도 DB 가 비어 있으면 의미 없음. JSONPath assertion 과 repository 조회를 함께 사용.
2. **fixture 는 `@BeforeEach` 에서 생성** — 매 테스트마다 cleanup 후 새로 만들기. 클래스 단위 `@BeforeAll` static fixture 는 격리가 깨지므로 지양.
3. **client/user 이름은 `createClient/createUser` 가 자동으로 `e2e-` prefix + 랜덤 suffix 부여** → 자동 cleanup 대상이 됨. 직접 prefix 를 다르게 쓰면 cleanup 안 되니 주의.
4. **테스트 이름은 한글 `@DisplayName` + 영문 메서드명** — 리포트 가독성을 위해.

---

## 자주 쓰는 패턴

### A. JSON 응답 검증
```java
mockMvc.perform(get("/admin/report/weekly/history")
        .header("Authorization", bearer(token))
        .param("clientId", client.getId().toString()))
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.totalElements").value(1))
    .andExpect(jsonPath("$.items[0].clientId").value(client.getId().toString()))
    .andExpect(jsonPath("$.items[0].triggerType").value("MANUAL_CLIENT"));
```

배열 사이즈는 `org.hamcrest.Matchers.hasSize`:
```java
.andExpect(jsonPath("$.recipients", hasSize(2)))
```

### B. EmailService mock 검증
```java
verify(emailService).sendEmailToUsersWithAttachment(
    anyList(), anyString(), anyString(), anyString(), any(byte[].class), anyString());

verify(emailService, never()).sendEmailToUsersWithAttachment(/* ... */);
```

### C. 외부 서비스 예외 시뮬레이션
```java
doThrow(new RuntimeException("smtp boom"))
    .when(emailService)
    .sendEmailToUsersWithAttachment(anyList(), anyString(), anyString(),
        anyString(), any(byte[].class), anyString());
```

`@BeforeEach` 에서 `reset(emailService)` 호출하면 다른 테스트에 stub 이 새지 않음.

### D. 인증 거부 케이스
```java
mockMvc.perform(get("/protected"))                     // 토큰 없음
    .andExpect(status().is4xxClientError());

mockMvc.perform(get("/protected").header("Authorization", "Bearer not-a-jwt"))
    .andExpect(status().is4xxClientError());
```

### E. 다른 client 와 격리 검증
```java
Client clientA = createClient("a");
Client clientB = createClient("b");
// ... 두 client 에 동작 시킴
mockMvc.perform(get("/admin/report/weekly/history")
        .header("Authorization", bearer(token))
        .param("clientId", clientA.getId().toString()))
    .andExpect(jsonPath("$.totalElements").value(/* clientA 만 */));
```

---

## 실행

### 전체
```bash
./gradlew test
```

### 단일 클래스
```bash
./gradlew test --tests "com.alchera.indoor_fire.e2e.WeeklyReportHistoryE2ETest"
```

### 단일 테스트
```bash
./gradlew test --tests "com.alchera.indoor_fire.e2e.WeeklyReportHistoryE2ETest.detail_returnsRecipientsWithUserId"
```

### 결과 리포트
```
build/reports/tests/test/index.html
build/test-results/test/TEST-*.xml
```

### 첫 실행 / 후속 실행 시간
- 첫 테스트: 컨테이너 시작 + Flyway 마이그레이션 적용으로 ~20–25초
- 같은 JVM 안 후속 테스트: sub-second (컨테이너 재사용)
- gradle daemon 종료 후 다시 돌리면 컨테이너부터 새로 띄움

---

## 트러블슈팅

### "Could not find a valid Docker environment"
Docker Desktop / colima / podman 이 실행 중이지 않음. `docker info` 가 정상 출력되는지 확인.

### Flyway "already exists, skipping" WARN
무해함. 일부 마이그레이션이 `CREATE TABLE IF NOT EXISTS` 패턴을 쓰고 있고 운영 DB 도 동일하게 동작함. `flyway.validate-on-migrate=false` 로 두고 있어서 차단되지 않음.

### 테스트가 다른 테스트 데이터를 보고 있음
- fixture 이름이 `e2e-` prefix 로 생성되었는지 확인 (`createClient/createUser` 사용)
- 다른 테스트가 만든 row 가 보인다면 `@BeforeEach` cleanup 이 동작했는지 확인
- 클래스 단위 `@BeforeAll static` 으로 fixture 를 만들면 cleanup 이 못 지움 → `@BeforeEach` 로 옮기기

### `@MockBean` stub 이 다른 테스트로 샘
- `@BeforeEach` 에 `reset(emailService)` 추가
- `@MockBean` 은 같은 컨텍스트 내에서 빈을 공유하므로, 첫 테스트에서 `doThrow` 한 게 두 번째 테스트에 그대로 남을 수 있음

### 컨텍스트가 한 번 더 뜸 (테스트 시간 늘어남)
- `@MockBean` 종류가 클래스마다 다르거나 `@TestPropertySource` 가 다르면 Spring 이 별도 컨텍스트를 캐시함
- `BaseE2ETest` 만 사용하면 컨텍스트가 한 번만 뜨도록 설계되어 있음. 클래스에서 추가로 `@MockBean`/`@TestPropertySource` 를 더하면 컨텍스트가 갈라질 수 있으니 가능한 base 에 모으기

### 인증 실패 (`Invalid JWT token`)
- `tokenFor(user)` / `adminToken()` 이 반환한 값을 그대로 헤더에 넣었는지 확인
- `bearer(token)` 헬퍼는 `"Bearer " + token` 을 만들어 줌
- 외부에서 발급된 토큰을 쓰지 말 것 (시크릿이 다를 수 있음). 항상 `JwtUtil` 로 즉석 발급.

### Postgres 컨테이너가 안 뜸 / 너무 느림
- Apple Silicon: Postgres 16 image 는 arm64 native 가 있음. Docker Desktop 의 "Use Rosetta" 옵션이 켜져 있다면 끄면 빨라짐
- 처음 한 번만 image pull 하고 이후엔 캐시 사용

---

## 새 기능 추가 시 체크리스트

1. [ ] 도메인 코드 작성 (entity, repository, service, controller)
2. [ ] Flyway 마이그레이션 추가 (있다면)
3. [ ] **E2E 테스트 클래스 추가** — `BaseE2ETest` 상속, 신규 엔드포인트마다 happy path + 음성 케이스
4. [ ] DB 사이드이펙트 검증 — repository 로 row 직접 조회
5. [ ] 외부 호출이 있으면 `@MockBean` 으로 mock + `verify(...)` 호출 검증
6. [ ] `./gradlew test` 통과 확인 후 PR

---

## 현재 커버리지 (2026-05-06 기준)

| 클래스 | 케이스 |
|---|---|
| `AuthorizationE2ETest` | 3 (토큰 없음 / 깨진 토큰 / 정상) |
| `WeeklyReportHistoryE2ETest` | 11 (MANUAL_CUSTOM 매칭/비매칭, MANUAL_CLIENT, SKIPPED, FAILED, 목록 필터 3종, 페이지 메타, 상세, 404) |

E2E 인프라가 안정화되었으므로 향후 모든 신규 백엔드 기능은 위 패턴을 따라 동일 base 위에 테스트를 추가합니다.
