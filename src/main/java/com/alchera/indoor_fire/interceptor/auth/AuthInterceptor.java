package com.alchera.indoor_fire.interceptor.auth;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.alchera.indoor_fire.database.entity.Session;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.PlatformType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.session.SessionService;
import com.alchera.indoor_fire.util.jwt.JwtUtil;
import com.alchera.indoor_fire.util.request_source.RequestSourceUtil;

import io.jsonwebtoken.ExpiredJwtException;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

  @Autowired
  private JwtUtil jwtUtil;

  @Autowired
  private SessionService sessionService;

  @Autowired
  private ClientService clientService;

  @Autowired
  private UserRepository userRepository;

  private static UUID adminClientId = null;

  @PostConstruct
  public void init() throws FireScoutError {
    adminClientId = clientService.getClientByName("admin").getId();
    if (adminClientId == null) {
      log.error("Admin client ID is null");
      throw new FireScoutError(BaseResponseEnumCode.CODE_11);
    }
    log.warn("Admin client ID: {}", adminClientId);
  }

  @SuppressWarnings("null")
  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
      throws FireScoutError {

    RequestSourceUtil.generateRequestSource(request);
    final String requestTokenHeader = request.getHeader(jwtUtil.getHeader());

    if (requestTokenHeader != null && requestTokenHeader.startsWith("Bearer ")) {
      String jwtToken = requestTokenHeader.substring(7);
      try {
        Boolean isValid = jwtUtil.validateToken(jwtToken);
        if (isValid) {
          Map<String, Object> claims = jwtUtil.extractAllClaims(jwtToken);
          String clientId = (String) claims.get("clientId");
          String userId = (String) claims.get("userId");
          
          // Support both new deviceId and legacy accountId for backward compatibility
          String deviceId = (String) claims.get("deviceId");
          String accountId = (String) claims.get("accountId");
          
          // Use deviceId if available, otherwise fall back to accountId (legacy token)
          String finalDeviceId = deviceId != null ? deviceId : accountId;

          /*
           * 250514(정지용) : 임시적으로 중복 로그인을 허용하기 위해 주석 처리
           */
          // if (!adminClientId.equals(UUID.fromString(clientId))) {
          // String sessionIdStr = (String) claims.get("sessionId");
          // if (sessionIdStr == null) {
          // log.error("Session ID is null");
          // throw new FireScoutError(BaseResponseEnumCode.CODE_12);
          // }
          // UUID sessionId = null;
          // try {
          // sessionId = UUID.fromString(sessionIdStr);
          // } catch (IllegalArgumentException e) {
          // log.error("Invalid Session ID format: {}", sessionIdStr);
          // throw new FireScoutError(BaseResponseEnumCode.CODE_12);
          // }

          // Session session = sessionService.getSessionById(sessionId);
          // if (session == null) {
          // log.error("Session not found");
          // throw new FireScoutError(BaseResponseEnumCode.CODE_12);
          // }

          // PlatformType sessionPlatformType = session.getPlatformType();
          // Boolean isValidSession = RequestSourceUtil.isValidRequestSource(request,
          // sessionPlatformType);
          // if (!isValidSession) {
          // log.error("Invalid request source");
          // throw new FireScoutError(BaseResponseEnumCode.CODE_12);
          // }
          // }

          // FSIF-1494: 삭제/비활성 사용자의 아직 유효한 토큰(유령 토큰) 차단.
          // 사용자 토큰(userId 존재)의 userId가 "활성 & 미삭제" 사용자가 아니면 재로그인 유도(CODE_03 -> 401).
          // 로그인 검증(findByLoginIdAndIsActiveTrueAndIsDeletedFalse)과 동일 기준이라
          // 하드삭제 + 소프트삭제(is_deleted) + 비활성(is_active=false)을 모두 차단한다.
          // 디바이스/레거시 토큰(userId 없음)과 정상 사용자에게는 영향 없음.
          if (userId != null) {
            boolean validUser;
            try {
              validUser = userRepository.findByIdAndIsActiveTrueAndIsDeletedFalse(UUID.fromString(userId)) != null;
            } catch (IllegalArgumentException e) {
              validUser = false;
            }
            if (!validUser) {
              log.error("Token userId is not an active user (deleted/inactive/unknown): {}", userId);
              throw new FireScoutError(BaseResponseEnumCode.CODE_03);
            }
          }

          request.setAttribute("clientId", clientId);
          request.setAttribute("userId", userId);
          request.setAttribute("deviceId", finalDeviceId);
          
          // Also set accountId for backward compatibility (same value as deviceId)
          request.setAttribute("accountId", finalDeviceId);

          log.info("claims: {}", claims);
          return true;
        } else {
          log.error("Invalid JWT token");
          throw new FireScoutError(BaseResponseEnumCode.CODE_03);
        }
      } catch (ExpiredJwtException e) {
        log.error("ExpiredJwtException: {}", e.getMessage());
        throw new FireScoutError(BaseResponseEnumCode.CODE_03);
      }
    }

    log.error("Authorization header is missing or invalid");
    throw new FireScoutError(BaseResponseEnumCode.CODE_03);
  }
}
