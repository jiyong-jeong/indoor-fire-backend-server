package com.alchera.indoor_fire.util.logger;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingResponseWrapper;

import com.alchera.indoor_fire.dto.etc.ApiLogHistoryDto;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class LoggerUtil {
  public ApiLogHistoryDto startApiLog(HttpServletRequest request, HttpServletResponse response, Object handler,
      Exception exception) {
    // 요청한 API 이름만, Path만 추출
    String uri = request.getRequestURI().substring(request.getContextPath().length());
    // 요청 완료 시간, 년:월:일:시:분:초:밀리초
    String startTime = java.time.LocalDateTime.now().toString();
    // 에러가 발생한 경우, 에러 메시지
    String errorMessage = exception == null ? "" : exception.getMessage();

    String clientIp = resolveClientIp(request);
    String method = request.getMethod();

    // API 호출에 대한 history를 남긴다.
    log.info("API URI: {}, Start Time: {}", uri, startTime);
    // log.info("Error message: " + errorMessage);
    if (exception != null) {
      log.error("Error message: " + errorMessage);
    }

    ApiLogHistoryDto apiLogHistoryDto = new ApiLogHistoryDto();
    apiLogHistoryDto.setApiName(uri);
    apiLogHistoryDto.setStartTime(startTime);
    apiLogHistoryDto.setClientIp(clientIp);
    apiLogHistoryDto.setMethod(method);

    return apiLogHistoryDto;
  }

  public ApiLogHistoryDto endApiLog(HttpServletRequest request, HttpServletResponse response, Object handler,
      Exception exception) {
    // 상태 코드
    int status = response.getStatus();
    // 요청한 API 이름만, Path만 추출
    String uri = request.getRequestURI().substring(request.getContextPath().length());
    // 요청 완료 시간, 년:월:일:시:분:초:밀리초
    String endTime = java.time.LocalDateTime.now().toString();
    // 에러가 발생한 경우, 에러 메시지
    String errorMessage = "";

    if (exception != null) {
      errorMessage = exception.getMessage();
    } else if (response.getStatus() != 200) {
      ContentCachingResponseWrapper responseWrapper;
      if (response instanceof ContentCachingResponseWrapper) {
        responseWrapper = (ContentCachingResponseWrapper) response;
      } else {
        responseWrapper = new ContentCachingResponseWrapper(response);
      }
      errorMessage = new String(responseWrapper.getContentAsByteArray());
    }

    // API 호출에 대한 history를 남긴다.
    log.info("API URI: {}, Status: {}, End Time: {}", uri, status, endTime);
    // log.info("Error message: " + errorMessage);
    if (exception != null) {
      log.error("Error message: " + errorMessage);
    } else if (errorMessage != "") {
      log.info("Fail message: " + errorMessage);
    }

    // API History 비활성화로 인한 null 처리
    Object idAttribute = request.getAttribute("id");
    log.info("id: {}", idAttribute);
    ApiLogHistoryDto apiLogHistoryDto = new ApiLogHistoryDto();
    if (idAttribute != null) {
      apiLogHistoryDto.setId(UUID.fromString(idAttribute.toString()));
    }
    apiLogHistoryDto.setApiName(uri);
    apiLogHistoryDto.setStatus(String.valueOf(status));
    apiLogHistoryDto.setEndTime(endTime);
    apiLogHistoryDto.setErrorMessage(errorMessage);

    if (request.getAttribute("clientId") != null) {
      UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
      apiLogHistoryDto.setClientId(clientId);
    }

    if (request.getAttribute("deviceId") != null) {
      UUID deviceId = UUID.fromString(request.getAttribute("deviceId").toString());
      apiLogHistoryDto.setDeviceId(deviceId);
    }

    return apiLogHistoryDto;
  }

  /**
   * 진원지(client IP)를 확정한다. ALB 등 프록시 뒤에서는 getRemoteAddr() 가 프록시 IP 를 반환하므로
   * X-Forwarded-For 의 최초(left-most) 항목을 우선 사용한다. 헤더가 없으면 remote addr 로 폴백한다.
   */
  static String resolveClientIp(HttpServletRequest request) {
    String forwardedFor = request.getHeader("X-Forwarded-For");
    if (forwardedFor != null && !forwardedFor.isBlank()) {
      // "client, proxy1, proxy2" 형태 — 최초 client 가 진원지
      return forwardedFor.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }

}
