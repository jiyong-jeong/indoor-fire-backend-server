package com.alchera.indoor_fire.util.request_source;

import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.database.types.PlatformType;
import com.alchera.indoor_fire.dto.error.FireScoutError;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class RequestSourceUtil {

  public static void generateRequestSource(HttpServletRequest request) {

    final String userAgent = request.getHeader("User-Agent");
    String requestSourceFromUserAgent = identifyRequestSourceFromUserAgent(userAgent);
    request.setAttribute("userAgent", userAgent);
    request.setAttribute("requestSourceFromUserAgent", requestSourceFromUserAgent);

    final String customHeader = request.getHeader("X-Request-Source");
    String requestSourceFromCustomHeader = identifyRequestSourceFromCustomHeader(customHeader);
    request.setAttribute("requestSourceFromCustomHeader", requestSourceFromCustomHeader);
    request.setAttribute("customHeader", customHeader);
  }

  private static String identifyRequestSourceFromUserAgent(String userAgent) {
    // 1. User-Agent 기반 판별
    if (userAgent != null) {
      userAgent = userAgent.toLowerCase();
      // 앱에서 보낸 요청 예: 특정 앱 식별자 포함
      if (userAgent.contains("mobile")) {
        return PlatformType.APP.getValue();
      }
      // 웹 브라우저 식별
      if (userAgent.contains("chrome") || userAgent.contains("firefox") || userAgent.contains("safari")) {
        return PlatformType.WEB.getValue();
      }
    }
    return PlatformType.WEB.getValue();
  }

  private static String identifyRequestSourceFromCustomHeader(String customHeader) {
    // 2. 커스텀 헤더 기반 판별
    if (customHeader != null) {
      if (customHeader.equalsIgnoreCase("APP")) {
        return PlatformType.APP.getValue();
      } else if (customHeader.equalsIgnoreCase("WEB")) {
        return PlatformType.WEB.getValue();
      }
    }
    return PlatformType.WEB.getValue();
  }

  public static PlatformType getRequestSource(HttpServletRequest request) throws FireScoutError {
    String requestSourceFromUserAgent = (String) request.getAttribute("requestSourceFromUserAgent");
    String requestSourceFromCustomHeader = (String) request.getAttribute("requestSourceFromCustomHeader");

    if (requestSourceFromCustomHeader != null) {
      return PlatformType.fromValue(requestSourceFromCustomHeader);
    } else if (requestSourceFromUserAgent != null) {
      return PlatformType.fromValue(requestSourceFromUserAgent);
    } else {
      return PlatformType.WEB;
    }
  }

  public static String getCustomHeader(HttpServletRequest request) {
    return (String) request.getAttribute("customHeader");
  }

  public static String getUserAgent(HttpServletRequest request) {
    return (String) request.getAttribute("userAgent");
  }

  public static Boolean isValidRequestSource(HttpServletRequest request, PlatformType sessionPlatformType)
      throws FireScoutError {
    PlatformType requestSourceFromCustomHeader = PlatformType
        .fromValue((String) request.getAttribute("requestSourceFromCustomHeader"));

    if (requestSourceFromCustomHeader != null) {
      if (requestSourceFromCustomHeader.equals(sessionPlatformType)) {
        return true;
      } else {
        return false;
      }
    }

    PlatformType requestSourceFromUserAgent = PlatformType
        .fromValue((String) request.getAttribute("requestSourceFromUserAgent"));

    if (requestSourceFromUserAgent != null) {
      if (requestSourceFromUserAgent.equals(sessionPlatformType)) {
        return true;
      } else {
        return false;
      }
    } else {
      return false;
    }
  }
}
