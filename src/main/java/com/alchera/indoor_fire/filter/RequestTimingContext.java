package com.alchera.indoor_fire.filter;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 요청 범위 단계별 소요 시간 누적기.
 *
 * 컨트롤러가 진입 시 {@link #handlerStart}, 각 구간마다 {@link #mark} 를 호출하면
 * {@link RequestTimingFilter} 가 요청 종료 시 한 줄로 합쳐 출력한다.
 * (total / recv=본문 수신 / handler=컨트롤러 처리 + 구간별 elapsed)
 */
public final class RequestTimingContext {

  public static final String ATTR_HANDLER_START = "reqTiming.handlerStart";
  public static final String ATTR_STAGES = "reqTiming.stages";

  private RequestTimingContext() {
  }

  /** 컨트롤러 메서드 진입 시각 기록. 필터 시작~이 시점 차이가 멀티파트 본문 수신 시간이 된다. */
  public static void handlerStart(HttpServletRequest request) {
    request.setAttribute(ATTR_HANDLER_START, System.currentTimeMillis());
  }

  /** 단계 하나의 소요 시간을 적립한다. 예: mark(req, "s3", 40) → "s3=40ms" */
  public static void mark(HttpServletRequest request, String stage, long elapsedMs) {
    StringBuilder sb = (StringBuilder) request.getAttribute(ATTR_STAGES);
    if (sb == null) {
      sb = new StringBuilder();
      request.setAttribute(ATTR_STAGES, sb);
    }
    if (sb.length() > 0) {
      sb.append(' ');
    }
    sb.append(stage).append('=').append(elapsedMs).append("ms");
  }
}
