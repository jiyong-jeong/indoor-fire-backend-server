package com.alchera.indoor_fire.util.logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class LoggerUtilTest {

  @Mock private HttpServletRequest request;

  @Test
  @DisplayName("X-Forwarded-For 단일 IP 는 그대로 진원지로 사용한다")
  void singleForwardedFor_isClientIp() {
    when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.7");

    assertThat(LoggerUtil.resolveClientIp(request)).isEqualTo("203.0.113.7");
  }

  @Test
  @DisplayName("X-Forwarded-For 다중 홉이면 최초(left-most) client IP 를 진원지로 사용한다")
  void multipleForwardedFor_picksOriginalClient() {
    when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.7, 192.0.2.200, 192.0.2.19");

    assertThat(LoggerUtil.resolveClientIp(request)).isEqualTo("203.0.113.7");
  }

  @Test
  @DisplayName("X-Forwarded-For 항목 주변 공백은 제거한다")
  void forwardedFor_trimsWhitespace() {
    when(request.getHeader("X-Forwarded-For")).thenReturn("  203.0.113.7 ,192.0.2.200");

    assertThat(LoggerUtil.resolveClientIp(request)).isEqualTo("203.0.113.7");
  }

  @Test
  @DisplayName("X-Forwarded-For 가 없으면 remote addr 로 폴백한다")
  void noForwardedFor_fallsBackToRemoteAddr() {
    when(request.getHeader("X-Forwarded-For")).thenReturn(null);
    lenient().when(request.getRemoteAddr()).thenReturn("192.0.2.19");

    assertThat(LoggerUtil.resolveClientIp(request)).isEqualTo("192.0.2.19");
  }

  @Test
  @DisplayName("X-Forwarded-For 가 공백 문자열이면 remote addr 로 폴백한다")
  void blankForwardedFor_fallsBackToRemoteAddr() {
    when(request.getHeader("X-Forwarded-For")).thenReturn("   ");
    lenient().when(request.getRemoteAddr()).thenReturn("192.0.2.19");

    assertThat(LoggerUtil.resolveClientIp(request)).isEqualTo("192.0.2.19");
  }
}
