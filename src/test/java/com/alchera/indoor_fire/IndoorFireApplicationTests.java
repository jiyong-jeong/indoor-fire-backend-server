package com.alchera.indoor_fire;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.e2e.BaseE2ETest;

/**
 * 애플리케이션 컨텍스트 로딩 스모크 테스트.
 *
 * 기존 구현은 데이터소스 없이 전체 컨텍스트를 띄우려다 실패했다. BaseE2ETest 의
 * Testcontainers PostgreSQL + Flyway 하니스를 재사용해 실제 기동 가능한 형태로 보강한다.
 */
class IndoorFireApplicationTests extends BaseE2ETest {

  @Test
  @DisplayName("스프링 컨텍스트가 정상적으로 로딩된다")
  void contextLoads() {
  }
}
