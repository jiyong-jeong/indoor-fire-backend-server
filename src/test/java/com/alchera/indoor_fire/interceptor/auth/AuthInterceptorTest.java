package com.alchera.indoor_fire.interceptor.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.util.jwt.JwtUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * FSIF-1494: AuthInterceptor 의 "유령 토큰(삭제/비활성 사용자의 유효 토큰)" 차단 분기 회귀 테스트.
 * 인증 경계이므로 아래 4가지 경로를 고정한다.
 */
class AuthInterceptorTest {

  private static final String TOKEN = "test.jwt.token";

  private JwtUtil jwtUtil;
  private UserRepository userRepository;
  private AuthInterceptor interceptor;
  private HttpServletRequest request;
  private HttpServletResponse response;

  @BeforeEach
  void setUp() {
    jwtUtil = mock(JwtUtil.class);
    userRepository = mock(UserRepository.class);
    interceptor = new AuthInterceptor();
    ReflectionTestUtils.setField(interceptor, "jwtUtil", jwtUtil);
    ReflectionTestUtils.setField(interceptor, "userRepository", userRepository);

    request = mock(HttpServletRequest.class);
    response = mock(HttpServletResponse.class);

    when(jwtUtil.getHeader()).thenReturn("Authorization");
    when(request.getHeader("Authorization")).thenReturn("Bearer " + TOKEN);
    when(jwtUtil.validateToken(TOKEN)).thenReturn(true);
  }

  private void stubClaims(String userId) {
    Map<String, Object> claims = new HashMap<>();
    claims.put("clientId", UUID.randomUUID().toString());
    if (userId != null) {
      claims.put("userId", userId);
    } else {
      claims.put("deviceId", UUID.randomUUID().toString());
    }
    when(jwtUtil.extractAllClaims(TOKEN)).thenReturn(claims);
  }

  @Test
  @DisplayName("디바이스/레거시 토큰(userId 없음) → 통과, 사용자 조회 미호출")
  void deviceToken_withoutUserId_passesWithoutUserLookup() throws Exception {
    stubClaims(null);

    boolean result = interceptor.preHandle(request, response, new Object());

    assertTrue(result);
    verify(userRepository, never()).findByIdAndIsActiveTrueAndIsDeletedFalse(any());
  }

  @Test
  @DisplayName("활성 & 미삭제 사용자 토큰 → 통과")
  void activeUser_passes() throws Exception {
    UUID userId = UUID.randomUUID();
    stubClaims(userId.toString());
    when(userRepository.findByIdAndIsActiveTrueAndIsDeletedFalse(userId)).thenReturn(mock(User.class));

    boolean result = interceptor.preHandle(request, response, new Object());

    assertTrue(result);
  }

  @Test
  @DisplayName("삭제/비활성/미존재 사용자 토큰(유령 토큰) → CODE_03")
  void ghostOrDeletedUser_throwsCode03() {
    UUID userId = UUID.randomUUID();
    stubClaims(userId.toString());
    when(userRepository.findByIdAndIsActiveTrueAndIsDeletedFalse(userId)).thenReturn(null);

    FireScoutError ex = assertThrows(FireScoutError.class,
        () -> interceptor.preHandle(request, response, new Object()));
    assertEquals(BaseResponseEnumCode.CODE_03, ex.getCode());
  }

  @Test
  @DisplayName("잘못된 UUID 형식의 userId → CODE_03")
  void malformedUserId_throwsCode03() {
    stubClaims("not-a-valid-uuid");

    FireScoutError ex = assertThrows(FireScoutError.class,
        () -> interceptor.preHandle(request, response, new Object()));
    assertEquals(BaseResponseEnumCode.CODE_03, ex.getCode());
    verify(userRepository, never()).findByIdAndIsActiveTrueAndIsDeletedFalse(any());
  }
}
