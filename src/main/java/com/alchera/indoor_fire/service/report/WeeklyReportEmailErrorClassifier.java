package com.alchera.indoor_fire.service.report;

/**
 * 주간 리포트 이메일 송신 실패의 원문 SMTP 에러를 담당자가 인지하기 쉬운 한글 사유로 매핑한다(FSIF-1437 후속).
 *
 * Slack 노티에는 이 한글 사유만 노출하고, 원문 SMTP 메시지는 발송 히스토리/로그에만 남긴다(담당자 답변 3-a).
 * 대표 케이스에 해당하지 않는 오류는 {@link #FALLBACK} 로 표시한다.
 */
final class WeeklyReportEmailErrorClassifier {

  static final String FALLBACK = "메일 발송 오류(기타)";

  private WeeklyReportEmailErrorClassifier() {
  }

  static String toKoreanReason(String rawError) {
    if (rawError == null || rawError.isBlank()) {
      return FALLBACK;
    }
    String e = rawError.toLowerCase();

    if (containsAny(e, "authentication", "auth failed", "authenticat", "535", "5.7.8",
        "username and password", "not authenticated", "invalid credentials",
        "login failed", "password not accepted")) {
      return "인증 실패";
    }
    if (containsAny(e, "mailbox", "user unknown", "unknown user", "no such user",
        "does not exist", "5.1.1", "550 5.1", "recipient not found", "no mailbox",
        "quota", "over quota", "552", "5.2.2", "mailbox full", "insufficient storage",
        "account is full")) {
      return "메일박스 없음·용량초과";
    }
    if (containsAny(e, "invalid address", "invalid addresses", "bad address", "address syntax",
        "malformed", "501", "553", "5.1.3", "5.1.7", "recipient address rejected",
        "syntax error")) {
      return "수신자 주소 오류";
    }
    if (containsAny(e, "spam", "blocked", "blacklist", "block list", "554", "5.7.1",
        "policy", "denied", "rejected", "content rejected", "refused by")) {
      return "스팸 차단·거부";
    }
    if (containsAny(e, "timeout", "timed out", "connection", "couldn't connect",
        "could not connect", "unreachable", "no route", "network", "connection reset",
        "socket")) {
      return "연결·타임아웃";
    }
    return FALLBACK;
  }

  private static boolean containsAny(String haystack, String... needles) {
    for (String needle : needles) {
      if (haystack.contains(needle)) {
        return true;
      }
    }
    return false;
  }
}
