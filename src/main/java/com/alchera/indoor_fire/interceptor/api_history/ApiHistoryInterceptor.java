package com.alchera.indoor_fire.interceptor.api_history;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.alchera.indoor_fire.database.entity.ApiHistories;
import com.alchera.indoor_fire.dto.etc.ApiLogHistoryDto;
import com.alchera.indoor_fire.service.apihistories.ApiHistoriesService;
import com.alchera.indoor_fire.util.logger.LoggerUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class ApiHistoryInterceptor implements HandlerInterceptor {
  @Autowired
  private LoggerUtil loggerUtil;

  @Autowired
  private ApiHistoriesService apiHistoriesService;

  @SuppressWarnings("null")
  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    log.info("ApiHistoryInterceptor.preHandle");
    ApiLogHistoryDto apiLogHistoryDto = loggerUtil.startApiLog(request, response, handler, null);

    // save api history
    ApiHistories savedApiLogHistoryDto = apiHistoriesService.saveApiHistories(apiLogHistoryDto.toEntity());
    request.setAttribute("id", savedApiLogHistoryDto.getId());
    log.info("ApiHistoryInterceptor.preHandle: id={}", savedApiLogHistoryDto.getId());
    return true;
  }

  @SuppressWarnings("null")
  @Override
  public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
      Exception exception) throws Exception {
    log.info("ApiHistoryInterceptor.afterCompletion");

    ApiLogHistoryDto apiLogHistoryDto = null;
    log.info("ApiHistoryInterceptor.afterCompletion: request.getRequestURI()={}", request.getRequestURI());

    apiLogHistoryDto = loggerUtil.endApiLog(request, response, handler, exception);
    apiHistoriesService.updateApiHistories(apiLogHistoryDto.toEntity());
  }
}
