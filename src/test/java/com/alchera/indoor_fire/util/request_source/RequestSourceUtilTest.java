package com.alchera.indoor_fire.util.request_source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alchera.indoor_fire.database.types.PlatformType;
import com.alchera.indoor_fire.dto.error.FireScoutError;

import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class RequestSourceUtilTest {

  @Mock private HttpServletRequest request;

  @Test
  @DisplayName("mobile User-Agent 는 APP 으로 판별된다")
  void mobileUserAgent_isApp() {
    when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0 (iPhone; Mobile) Safari");
    when(request.getHeader("X-Request-Source")).thenReturn(null);

    RequestSourceUtil.generateRequestSource(request);

    verify(request).setAttribute("requestSourceFromUserAgent", PlatformType.APP.getValue());
  }

  @Test
  @DisplayName("브라우저 User-Agent 는 WEB 으로 판별된다")
  void browserUserAgent_isWeb() {
    when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0 Chrome/120.0");
    when(request.getHeader("X-Request-Source")).thenReturn(null);

    RequestSourceUtil.generateRequestSource(request);

    verify(request).setAttribute("requestSourceFromUserAgent", PlatformType.WEB.getValue());
  }

  @Test
  @DisplayName("X-Request-Source=APP 커스텀 헤더는 APP 으로 판별된다")
  void customHeaderApp_isApp() {
    when(request.getHeader("User-Agent")).thenReturn(null);
    when(request.getHeader("X-Request-Source")).thenReturn("app");

    RequestSourceUtil.generateRequestSource(request);

    verify(request).setAttribute("requestSourceFromCustomHeader", PlatformType.APP.getValue());
  }

  @Test
  @DisplayName("getRequestSource 는 커스텀 헤더 속성을 우선한다")
  void getRequestSource_prefersCustomHeader() throws FireScoutError {
    // getRequestSource 는 두 속성을 모두 읽으므로 둘 다 스텁한다
    when(request.getAttribute("requestSourceFromUserAgent")).thenReturn(null);
    when(request.getAttribute("requestSourceFromCustomHeader")).thenReturn("WEB");

    assertThat(RequestSourceUtil.getRequestSource(request)).isEqualTo(PlatformType.WEB);
  }

  @Test
  @DisplayName("getUserAgent/getCustomHeader 는 저장된 속성을 반환한다")
  void getters_readAttributes() {
    when(request.getAttribute("userAgent")).thenReturn("agent-x");
    when(request.getAttribute("customHeader")).thenReturn("APP");

    assertThat(RequestSourceUtil.getUserAgent(request)).isEqualTo("agent-x");
    assertThat(RequestSourceUtil.getCustomHeader(request)).isEqualTo("APP");
  }
}
