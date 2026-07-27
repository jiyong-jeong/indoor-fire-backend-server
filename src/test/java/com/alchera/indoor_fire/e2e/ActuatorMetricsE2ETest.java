package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 관측성(actuator/prometheus) 노출 검증 — FSIF-1412.
 * 포스트모템 후속으로 JVM/Tomcat 메트릭을 외부 인증 없이(내부망 한정) 노출하는 구성을 고정한다.
 * 실제 임베디드 Tomcat(RANDOM_PORT)에 HTTP 로 요청해 endpoint 매핑·메트릭 바인딩을 그대로 검증한다.
 *  - /actuator/prometheus, /actuator/health 는 JWT 없이 접근 가능
 *  - JVM(GC·메모리), Tomcat(스레드풀·연결), HikariCP(커넥션풀) 지표가 실제로 렌더링된다
 *  - 노출 대상이 아닌 actuator 엔드포인트(env)는 노출되지 않는다
 *
 * HikariCP 지표는 수동 스케일아웃 기준(FSIF-1458)의 앱 특화 계층 후보(풀 포화율 active/max)의
 * 원천이므로, 자동 바인딩된 hikaricp_* 가 실제로 스크랩 응답에 나타나는지 회귀로 고정한다.
 */
class ActuatorMetricsE2ETest extends BaseE2ETest {

  // actuator 는 운영과 동일하게 별도 management 포트로 노출된다 (테스트는 0=랜덤 바인딩).
  @LocalManagementPort private int managementPort;

  @Autowired private TestRestTemplate restTemplate;

  private String url(String path) {
    return "http://localhost:" + managementPort + path;
  }

  @Test
  @DisplayName("/actuator/prometheus 는 토큰 없이 200 으로 응답한다")
  void prometheus_withoutToken_isAccessible() {
    ResponseEntity<String> res = restTemplate.getForEntity(url("/actuator/prometheus"), String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  @DisplayName("/actuator/health 는 토큰 없이 200 으로 응답한다")
  void health_withoutToken_isAccessible() {
    ResponseEntity<String> res = restTemplate.getForEntity(url("/actuator/health"), String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  @DisplayName("/actuator/prometheus 에 JVM(GC·메모리) 지표가 노출된다")
  void prometheus_exposesJvmMetrics() {
    String body = scrape();
    assertThat(body).contains("jvm_memory_used_bytes");
    assertThat(body).contains("jvm_gc");
  }

  @Test
  @DisplayName("/actuator/prometheus 에 Tomcat 스레드풀·연결 지표가 노출된다")
  void prometheus_exposesTomcatMetrics() {
    String body = scrape();
    // server.tomcat.mbeanregistry.enabled=true + 실제 임베디드 Tomcat 기동으로 노출된다.
    assertThat(body).contains("tomcat_threads_config_max_threads");
    assertThat(body).contains("tomcat_threads_busy_threads");
    assertThat(body).contains("tomcat_threads_current_threads");
  }

  @Test
  @DisplayName("/actuator/prometheus 에 HikariCP 커넥션풀 지표가 노출된다")
  void prometheus_exposesHikariCpMetrics() {
    String body = scrape();
    // spring-boot-starter-data-jpa + actuator 조합으로 HikariDataSource 가 자동 바인딩되어
    // hikaricp_* 게이지가 노출된다. 포화율(active/max) 판단의 원천 지표.
    assertThat(body).contains("hikaricp_connections_max");
    assertThat(body).contains("hikaricp_connections_active");
    assertThat(body).contains("hikaricp_connections{");
  }

  @Test
  @DisplayName("노출 대상이 아닌 actuator 엔드포인트(env)는 노출되지 않는다")
  void nonExposedEndpoint_isNotExposed() {
    ResponseEntity<String> res = restTemplate.getForEntity(url("/actuator/env"), String.class);
    assertThat(res.getStatusCode()).isNotEqualTo(HttpStatus.OK);
  }

  private String scrape() {
    ResponseEntity<String> res = restTemplate.getForEntity(url("/actuator/prometheus"), String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    return res.getBody();
  }
}
