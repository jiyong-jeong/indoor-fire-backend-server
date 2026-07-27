package com.alchera.indoor_fire.util.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResponseIdParserUtilTest {

  private static final UUID ID = UUID.fromString("ab12cd34-1234-5678-9abc-def012345678");

  @Test
  @DisplayName("이벤트 ID 는 EVT 접두사 + MMdd + 시각문자 + 분 + UUID조각 형식을 따른다")
  void parseEventId_format() {
    String id = ResponseIdParserUtil.parseEventId(ID, LocalDateTime.of(2024, 3, 9, 13, 5));
    // 13시 → (char)('A' + 12) = 'M', 분 05
    assertThat(id).isEqualTo("EVT-0309M05-AB12");
  }

  @Test
  @DisplayName("카메라 ID 는 CAM 접두사를 사용한다")
  void parseCameraId_prefix() {
    String id = ResponseIdParserUtil.parseCameraId(ID, LocalDateTime.of(2024, 12, 25, 1, 30));
    // 1시 → 'A', 분 30
    assertThat(id).isEqualTo("CAM-1225A30-AB12");
  }

  @Test
  @DisplayName("0시는 시각문자 X 로 표기한다")
  void midnight_mapsToX() {
    String id = ResponseIdParserUtil.parseEventId(ID, LocalDateTime.of(2024, 1, 1, 0, 0));
    assertThat(id).startsWith("EVT-0101X00-");
  }

  @Test
  @DisplayName("출력은 항상 정규 형식과 일치한다")
  void output_matchesRegex() {
    String id = ResponseIdParserUtil.parseEventId(ID, LocalDateTime.of(2024, 7, 1, 23, 59));
    assertThat(id).matches("EVT-\\d{4}[A-X]\\d{2}-[A-Z]{2}\\d{2}");
  }
}
