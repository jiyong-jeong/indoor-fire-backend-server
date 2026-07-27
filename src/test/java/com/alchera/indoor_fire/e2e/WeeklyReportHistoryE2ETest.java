package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.entity.WeeklyReportHistory;
import com.alchera.indoor_fire.database.entity.WeeklyReportHistoryRecipient;
import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;

class WeeklyReportHistoryE2ETest extends BaseE2ETest {

  private static final String START = "2026-04-27";
  private static final String END = "2026-05-03";

  private Client testClient;
  private User testUser;
  private String token;

  @BeforeEach
  void seedFixture() {
    testClient = createClient("client");
    testUser = createUser(testClient, "e2e-target@test.com");
    token = adminToken();
    reset(emailService);
  }

  // ----- send: MANUAL_CUSTOM (registered email matched to user_id) -----

  @Test
  @DisplayName("MANUAL_CUSTOM 발송 - 등록 user 의 이메일이면 user_id 매칭됨")
  void customRecipients_registeredEmail_matchesUserId() throws Exception {
    mockMvc.perform(post(
            "/admin/report/weekly/confirm/{cid}/custom-recipients", testClient.getId())
        .param("startDate", START)
        .param("endDate", END)
        .param("emails", testUser.getEmail())
        .header("Authorization", bearer(token)))
        .andExpect(status().isOk());

    List<WeeklyReportHistory> rows = historyRepository.findAll();
    assertThat(rows).hasSize(1);
    WeeklyReportHistory h = rows.get(0);
    assertThat(h.getClientId()).isEqualTo(testClient.getId());
    assertThat(h.getTriggerType()).isEqualTo(ReportTriggerType.MANUAL_CUSTOM);
    assertThat(h.getStatus()).isEqualTo(ReportSendStatus.SUCCESS);
    assertThat(h.getRecipientCount()).isEqualTo(1);
    assertThat(h.getErrorMessage()).isNull();

    List<WeeklyReportHistoryRecipient> recs = recipientRepository.findByHistoryId(h.getId());
    assertThat(recs).hasSize(1);
    assertThat(recs.get(0).getEmail()).isEqualTo(testUser.getEmail());
    assertThat(recs.get(0).getUserId()).isEqualTo(testUser.getId());

    verify(emailService).sendEmailToUsersWithAttachment(
        anyList(), anyString(), anyString(), anyString(), any(byte[].class), anyString());
  }

  // ----- send: MANUAL_CUSTOM (unknown email -> user_id NULL) -----

  @Test
  @DisplayName("MANUAL_CUSTOM 발송 - 미등록 이메일은 user_id 가 NULL")
  void customRecipients_unknownEmail_storesNullUserId() throws Exception {
    mockMvc.perform(post(
            "/admin/report/weekly/confirm/{cid}/custom-recipients", testClient.getId())
        .param("startDate", START)
        .param("endDate", END)
        .param("emails", "stranger@external.com")
        .header("Authorization", bearer(token)))
        .andExpect(status().isOk());

    List<WeeklyReportHistory> rows = historyRepository.findAll();
    assertThat(rows).hasSize(1);
    List<WeeklyReportHistoryRecipient> recs = recipientRepository.findByHistoryId(rows.get(0).getId());
    assertThat(recs).hasSize(1);
    assertThat(recs.get(0).getEmail()).isEqualTo("stranger@external.com");
    assertThat(recs.get(0).getUserId()).isNull();
  }

  // ----- send: MANUAL_CLIENT (registered users path) -----

  @Test
  @DisplayName("MANUAL_CLIENT 발송 - 등록 user 만큼 recipient 행 생성")
  void confirm_registered_recordsAllRegisteredUsers() throws Exception {
    User another = createUser(testClient, "e2e-other@test.com");

    mockMvc.perform(post(
            "/admin/report/weekly/confirm/{cid}", testClient.getId())
        .param("startDate", START)
        .param("endDate", END)
        .header("Authorization", bearer(token)))
        .andExpect(status().isOk());

    List<WeeklyReportHistory> rows = historyRepository.findAll();
    assertThat(rows).hasSize(1);
    WeeklyReportHistory h = rows.get(0);
    assertThat(h.getTriggerType()).isEqualTo(ReportTriggerType.MANUAL_CLIENT);
    assertThat(h.getStatus()).isEqualTo(ReportSendStatus.SUCCESS);
    assertThat(h.getRecipientCount()).isEqualTo(2);

    List<WeeklyReportHistoryRecipient> recs = recipientRepository.findByHistoryId(h.getId());
    assertThat(recs).extracting(WeeklyReportHistoryRecipient::getUserId)
        .containsExactlyInAnyOrder(testUser.getId(), another.getId());
    assertThat(recs).extracting(WeeklyReportHistoryRecipient::getEmail)
        .containsExactlyInAnyOrder(testUser.getEmail(), another.getEmail());
  }

  // ----- send: SKIPPED when no recipients -----

  @Test
  @DisplayName("수신자 0명 (등록 user 없음) → status=SKIPPED, 메일은 발송 안 됨")
  void confirm_noRegisteredUsers_recordsSkipped() throws Exception {
    Client emptyClient = createClient("empty");

    mockMvc.perform(post(
            "/admin/report/weekly/confirm/{cid}", emptyClient.getId())
        .param("startDate", START)
        .param("endDate", END)
        .header("Authorization", bearer(token)))
        .andExpect(status().isOk());

    List<WeeklyReportHistory> rows = historyRepository.findAll();
    assertThat(rows).hasSize(1);
    WeeklyReportHistory h = rows.get(0);
    assertThat(h.getStatus()).isEqualTo(ReportSendStatus.SKIPPED);
    assertThat(h.getRecipientCount()).isZero();
    assertThat(h.getErrorMessage()).isEqualTo("No recipients configured");
    assertThat(recipientRepository.findByHistoryId(h.getId())).isEmpty();

    verify(emailService, never()).sendEmailToUsersWithAttachment(
        anyList(), anyString(), anyString(), anyString(), any(byte[].class), anyString());
  }

  // ----- send: FAILED when email service throws -----

  @Test
  @DisplayName("EmailService 가 throw → status=FAILED, error_message 기록")
  void emailServiceThrows_recordsFailed() throws Exception {
    doThrow(new RuntimeException("smtp boom"))
        .when(emailService)
        .sendEmailToUsersWithAttachment(
            anyList(), anyString(), anyString(), anyString(), any(byte[].class), anyString());

    mockMvc.perform(post(
            "/admin/report/weekly/confirm/{cid}/custom-recipients", testClient.getId())
        .param("startDate", START)
        .param("endDate", END)
        .param("emails", testUser.getEmail())
        .header("Authorization", bearer(token)))
        .andExpect(status().isOk());

    List<WeeklyReportHistory> rows = historyRepository.findAll();
    assertThat(rows).hasSize(1);
    WeeklyReportHistory h = rows.get(0);
    assertThat(h.getStatus()).isEqualTo(ReportSendStatus.FAILED);
    assertThat(h.getErrorMessage()).contains("smtp boom");
    // recipient 정보는 발송 시도 자체는 했으므로 history 에 함께 남는다
    assertThat(recipientRepository.findByHistoryId(h.getId())).hasSize(1);
  }

  // ----- list endpoint: filters -----

  @Test
  @DisplayName("GET /history?clientId — 해당 client 행만 반환, sentAt DESC")
  void list_filterByClientId_returnsOnlyMatching() throws Exception {
    Client other = createClient("other");
    User otherUser = createUser(other, "e2e-otheruser@test.com");

    triggerCustomSend(testClient.getId(), testUser.getEmail());
    triggerCustomSend(other.getId(), otherUser.getEmail());

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("clientId", testClient.getId().toString())
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].clientId").value(testClient.getId().toString()));
  }

  @Test
  @DisplayName("GET /history?triggerType — 해당 트리거 행만 반환")
  void list_filterByTriggerType_returnsOnlyMatching() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());
    triggerConfirmSend(testClient.getId());

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("clientId", testClient.getId().toString())
            .param("triggerType", "MANUAL_CUSTOM")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].triggerType").value("MANUAL_CUSTOM"));
  }

  @Test
  @DisplayName("GET /history?status=SUCCESS — 성공 행만 반환")
  void list_filterByStatus_returnsOnlyMatching() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());

    Client emptyClient = createClient("empty");
    triggerConfirmSend(emptyClient.getId()); // → SKIPPED

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("status", "SUCCESS")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].status").value("SUCCESS"));
  }

  @Test
  @DisplayName("GET /history 페이지 크기/메타 정상")
  void list_paginationMeta() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("size", "5")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(5))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  // ----- detail endpoint -----

  @Test
  @DisplayName("GET /history/{id} — recipients 함께 반환, user_id 매핑 확인")
  void detail_returnsRecipientsWithUserId() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());
    UUID historyId = historyRepository.findAll().get(0).getId();

    mockMvc.perform(get("/admin/report/weekly/history/{id}", historyId)
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history.id").value(historyId.toString()))
        .andExpect(jsonPath("$.history.triggerType").value("MANUAL_CUSTOM"))
        .andExpect(jsonPath("$.history.status").value("SUCCESS"))
        .andExpect(jsonPath("$.recipients", org.hamcrest.Matchers.hasSize(1)))
        .andExpect(jsonPath("$.recipients[0].email").value(testUser.getEmail()))
        .andExpect(jsonPath("$.recipients[0].userId").value(testUser.getId().toString()));
  }

  @Test
  @DisplayName("리포트 상태 — HW 비어 있고 selfAction=0 인 테스트 환경에서 NORMAL 로 기록")
  void reportStatus_noEvents_storesNormal() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());

    WeeklyReportHistory h = historyRepository.findAll().get(0);
    assertThat(h.getReportStatus()).isEqualTo(ReportOverallStatus.NORMAL);
  }

  @Test
  @DisplayName("GET /history?reportStatus=NORMAL — 종합 상태로 필터")
  void list_filterByReportStatus_returnsOnlyMatching() throws Exception {
    triggerCustomSend(testClient.getId(), testUser.getEmail());

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("reportStatus", "NORMAL")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].reportStatus").value("NORMAL"));

    mockMvc.perform(get("/admin/report/weekly/history")
            .param("reportStatus", "WARNING")
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  @DisplayName("GET /history/{없는id} → 404")
  void detail_missing_returns404() throws Exception {
    mockMvc.perform(get("/admin/report/weekly/history/{id}",
            UUID.fromString("00000000-0000-0000-0000-000000000000"))
            .header("Authorization", bearer(token)))
        .andExpect(status().isNotFound());
  }

  // ----- helpers -----

  private void triggerCustomSend(UUID clientId, String email) throws Exception {
    mockMvc.perform(post("/admin/report/weekly/confirm/{cid}/custom-recipients", clientId)
            .param("startDate", START)
            .param("endDate", END)
            .param("emails", email)
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk());
  }

  private void triggerConfirmSend(UUID clientId) throws Exception {
    mockMvc.perform(post("/admin/report/weekly/confirm/{cid}", clientId)
            .param("startDate", START)
            .param("endDate", END)
            .header("Authorization", bearer(token)))
        .andExpect(status().isOk());
  }
}
