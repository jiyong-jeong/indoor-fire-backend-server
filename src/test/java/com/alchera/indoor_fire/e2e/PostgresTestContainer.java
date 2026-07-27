package com.alchera.indoor_fire.e2e;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Singleton Postgres container shared across all E2E tests in the JVM.
 * Started once and reused — Flyway migrations run on first context load.
 */
public final class PostgresTestContainer {

  private static final PostgreSQLContainer<?> CONTAINER;

  static {
    CONTAINER = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("indoor_fire_e2e")
        .withUsername("test")
        .withPassword("test")
        .withReuse(false);
    CONTAINER.start();
  }

  private PostgresTestContainer() {}

  public static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", CONTAINER::getJdbcUrl);
    registry.add("spring.datasource.username", CONTAINER::getUsername);
    registry.add("spring.datasource.password", CONTAINER::getPassword);
    registry.add("spring.datasource.driverClassName", () -> "org.postgresql.Driver");
  }

  public static String jdbcUrl() {
    return CONTAINER.getJdbcUrl();
  }

  public static String username() {
    return CONTAINER.getUsername();
  }

  public static String password() {
    return CONTAINER.getPassword();
  }
}
