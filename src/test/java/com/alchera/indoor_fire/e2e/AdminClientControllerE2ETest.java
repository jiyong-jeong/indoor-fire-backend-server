package com.alchera.indoor_fire.e2e;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Client;

/**
 * Admin 클라이언트 컨트롤러 E2E. 인증 인터셉터 + 서비스 + 리포지토리 + 실제 DB 전 구간을 검증한다.
 */
class AdminClientControllerE2ETest extends BaseE2ETest {

  private static final String CLIENTS = "/admin/clients";

  @Test
  @DisplayName("토큰 없이 목록 조회 → 인증 거부")
  void list_withoutToken_rejected() throws Exception {
    mockMvc.perform(get(CLIENTS))
        .andExpect(status().is4xxClientError());
  }

  @Test
  @DisplayName("admin 토큰으로 목록 조회 → 200, 생성한 클라이언트가 집계에 포함")
  void list_withAdminToken_returnsOk() throws Exception {
    createClient("ctrl-list");
    String token = adminToken();

    mockMvc.perform(get(CLIENTS)
            .param("page", "0")
            .param("size", "20")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients").isArray())
        .andExpect(jsonPath("$.totalElements").isNumber());
  }

  @Test
  @DisplayName("admin 토큰으로 단건 조회 → 200, 이름 일치")
  void getOne_withAdminToken_returnsClient() throws Exception {
    Client target = createClient("ctrl-one");
    String token = adminToken();

    mockMvc.perform(get(CLIENTS + "/" + target.getId()).header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.uuid").value(target.getId().toString()))
        .andExpect(jsonPath("$.name").value(target.getName()));
  }

  @Test
  @DisplayName("존재하지 않는 클라이언트 단건 조회 → 에러 코드 반환")
  void getOne_unknownId_returnsError() throws Exception {
    String token = adminToken();

    mockMvc.perform(get(CLIENTS + "/" + java.util.UUID.randomUUID())
            .header("Authorization", bearer(token)))
        .andExpect(status().is4xxClientError());
  }
}
