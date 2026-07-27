package com.alchera.indoor_fire.e2e;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Generic harness sanity check: verifies that the auth interceptor + Testcontainers Postgres +
 * Flyway-migrated schema all wire up correctly. Pin one protected GET to confirm:
 *  - missing/invalid token → 401-class error (CODE_03)
 *  - valid token → 200
 */
class AuthorizationE2ETest extends BaseE2ETest {

  private static final String PROTECTED_PATH = "/admin/report/weekly/history";

  @Test
  @DisplayName("토큰 없이 보호된 GET → 인증 거부")
  void protectedEndpoint_withoutToken_isRejected() throws Exception {
    mockMvc.perform(get(PROTECTED_PATH))
        .andExpect(status().is4xxClientError());
  }

  @Test
  @DisplayName("형식 깨진 토큰 → 인증 거부")
  void protectedEndpoint_withMalformedToken_isRejected() throws Exception {
    mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer not-a-jwt"))
        .andExpect(status().is4xxClientError());
  }

  @Test
  @DisplayName("유효한 토큰 → 200")
  void protectedEndpoint_withValidToken_returnsOk() throws Exception {
    String token = adminToken();
    mockMvc.perform(get(PROTECTED_PATH).header("Authorization", bearer(token)))
        .andExpect(status().isOk());
  }
}
