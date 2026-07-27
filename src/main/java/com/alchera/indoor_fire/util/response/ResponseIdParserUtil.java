package com.alchera.indoor_fire.util.response;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseIdParserUtil {
  private static String constEventPrefix = "EVT";
  private static String constCameraPrefix = "CAM";

  public static String parseEventId(UUID id, LocalDateTime date) {
    // 접두사 3자리 (EVT 고정) + 타임스탬프 6자리 (MMDDHMM) + UUID 4자리 (영문 - Uppercase 2 + 숫자 2)
    return parseId(constEventPrefix, id, date);
  }

  public static String parseCameraId(UUID id, LocalDateTime date) {
    // 접두사 3자리 (CAM 고정) + 타임스탬프 6자리 (MMDDHMM) + UUID 4자리 (영문 - Uppercase 2 + 숫자 2)
    return parseId(constCameraPrefix, id, date);
  }

  private static String parseId(String prefix, UUID id, LocalDateTime date) {
    // 타임스탬프 생성: MMDDHMM 형식
    String timestamp = date.format(DateTimeFormatter.ofPattern("MMdd"))
        + convertHourToLetter(date.getHour())
        + String.format("%02d", date.getMinute());

    // UUID에서 영문 2개와 숫자 2개 추출
    String uuidPart = extractUuidPart(id.toString());

    return prefix + "-" + timestamp + "-" + uuidPart;
  }

  private static String convertHourToLetter(int hour) {
    // 0시는 X, 1시는 A, 2시는 B, ..., 23시는 W
    return (hour == 0) ? "X" : String.valueOf((char) ('A' + (hour - 1) % 24));
  }

  private static String extractUuidPart(String uuidString) {
    StringBuilder letters = new StringBuilder();
    StringBuilder digits = new StringBuilder();

    for (char c : uuidString.toCharArray()) {
      if (letters.length() < 2 && Character.isLetter(c)) {
        letters.append(Character.toUpperCase(c));
      } else if (digits.length() < 2 && Character.isDigit(c)) {
        digits.append(c);
      }

      if (letters.length() == 2 && digits.length() == 2) {
        break;
      }
    }

    return letters.toString() + digits.toString();
  }
}
