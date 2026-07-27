package com.alchera.indoor_fire.filter;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * 요청 단위 총 처리 시간을 로그로 남긴다(DB 적재 없음).
 *
 * 필터 체인 최외곽에 위치해 본문 read·컨트롤러 실행·응답 write 를 모두 포함한 실측 시간을 잡는다.
 * 컨트롤러 내부의 구간별 로그([VLM_RESPONSE]/[S3_*]/[DB_*] 등)와 합쳐 보면
 * "전체 시간 - 구간 합"으로 연결 수용/스레드 대기 등 컨트롤러 밖에서 소모된 시간도 추정할 수 있다.
 * 임계값 초과 시 WARN 으로 승격해 느린 요청을 grep 으로 바로 찾을 수 있다.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestTimingFilter extends OncePerRequestFilter {

  @Value("${request.timing.slow-threshold-ms:3000}")
  private long slowThresholdMs;

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    long start = System.currentTimeMillis();
    try {
      filterChain.doFilter(request, response);
    } finally {
      long elapsed = System.currentTimeMillis() - start;
      String method = request.getMethod();
      String uri = request.getRequestURI();
      int status = response.getStatus();

      // 컨트롤러가 handlerStart/mark 를 호출한 경우 본문 수신·처리·구간을 한 줄로 분해해 보여준다.
      StringBuilder detail = new StringBuilder();
      Object handlerStart = request.getAttribute(RequestTimingContext.ATTR_HANDLER_START);
      if (handlerStart instanceof Long) {
        long recv = (Long) handlerStart - start; // 필터 시작 ~ 컨트롤러 진입 = 멀티파트 본문 수신
        detail.append(" recv=").append(recv).append("ms handler=").append(elapsed - recv).append("ms");
      }
      Object stages = request.getAttribute(RequestTimingContext.ATTR_STAGES);
      if (stages != null) {
        detail.append(" [").append(stages).append(']');
      }

      if (elapsed >= slowThresholdMs) {
        log.warn("[REQUEST_TIMING][SLOW] {} {} status={} total={}ms{}", method, uri, status, elapsed, detail);
      } else {
        log.info("[REQUEST_TIMING] {} {} status={} total={}ms{}", method, uri, status, elapsed, detail);
      }
    }
  }
}
