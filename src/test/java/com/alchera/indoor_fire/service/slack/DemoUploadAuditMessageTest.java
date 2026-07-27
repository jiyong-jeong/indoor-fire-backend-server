package com.alchera.indoor_fire.service.slack;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.dto.internal.DemoUploadAuditDeviceDto;

@DisplayName("SlackService.buildDemoUploadAuditMessage — 실시간 업로드 옵션 감사 알림 본문 구성(FSIF-1453)")
class DemoUploadAuditMessageTest {

  private final LocalDateTime runTime = LocalDateTime.of(2026, 7, 14, 9, 0);

  @Test
  @DisplayName("ON device 가 0대면 '이상 없음' 리포트를 구성하고 멘션은 넣지 않는다")
  void emptyList_buildsAllClearReport() {
    String msg = SlackService.buildDemoUploadAuditMessage(List.of(), "QA", "<!channel>", runTime);

    assertThat(msg).contains("[QA]");
    assertThat(msg).contains("이상 없음");
    assertThat(msg).doesNotContain("<!channel>");
  }

  @Test
  @DisplayName("ON device 가 있으면 환경 라벨·건수·멘션·device name/description·조치 가이드를 포함한다")
  void withDevices_includesMentionAndDeviceDetails() {
    List<DemoUploadAuditDeviceDto> devices = List.of(
        DemoUploadAuditDeviceDto.builder()
            .deviceName("demo-cam-01")
            .deviceDescription("시연장 A 카메라")
            .clientName("알케라")
            .imageCaptureInterval(1)
            .build(),
        DemoUploadAuditDeviceDto.builder()
            .deviceName("demo-cam-02")
            .deviceDescription(null)
            .clientName(null)
            .imageCaptureInterval(null)
            .build());

    String msg = SlackService.buildDemoUploadAuditMessage(devices, "PROD", "<!subteam^CS>", runTime);

    assertThat(msg).contains("[PROD]");
    assertThat(msg).contains("2대");
    assertThat(msg).contains("<!subteam^CS>");
    assertThat(msg).contains("demo-cam-01");
    assertThat(msg).contains("시연장 A 카메라");
    assertThat(msg).contains("고객사: 알케라");
    assertThat(msg).contains("캡처 주기: 1초");
    // description 이 없으면 '(설명 없음)' 으로 대체
    assertThat(msg).contains("demo-cam-02");
    assertThat(msg).contains("(설명 없음)");
    // 조치 가이드(Backoffice 옵션 OFF)
    assertThat(msg).contains("Backoffice");
    assertThat(msg).contains("OFF");
  }

  @Test
  @DisplayName("멘션이 비어 있으면 건수 안내 뒤에 멘션을 붙이지 않는다")
  void blankMention_omitsMention() {
    List<DemoUploadAuditDeviceDto> devices = List.of(
        DemoUploadAuditDeviceDto.builder().deviceName("d1").deviceDescription("desc").build());

    String msg = SlackService.buildDemoUploadAuditMessage(devices, "QA", "", runTime);

    assertThat(msg).contains("발견되었습니다.\n");
  }
}
