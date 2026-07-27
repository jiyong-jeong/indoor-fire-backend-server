package com.alchera.indoor_fire.service.session;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Session;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.repository.SessionRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.PlatformType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.util.request_source.RequestSourceUtil;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class SessionService {

  @Value("${jwt.expiration}")
  // jwt.expiration=15552000000 // 6개월, 180일
  private String expiration;

  private final SessionRepository sessionRepository;

  private final UserRepository userRepository;

  public SessionService(SessionRepository sessionRepository,
      UserRepository userRepository) {
    this.sessionRepository = sessionRepository;
    this.userRepository = userRepository;
  }

  public Session createSession(
      User user,
      HttpServletRequest request) throws FireScoutError {

    PlatformType platformType = RequestSourceUtil.getRequestSource(request);

    Session existingSession = sessionRepository
        .findByUserAndPlatformType(user, platformType);

    if (existingSession != null) {
      // 기존 세션이 존재하는 경우, 세션을 삭제하고 새로 생성
      sessionRepository.delete(existingSession);
    }

    String customHeader = RequestSourceUtil.getCustomHeader(request);
    String userAgent = RequestSourceUtil.getUserAgent(request);
    LocalDateTime createdAt = LocalDateTime.now();
    long expirationMillis = Long.parseLong(expiration);
    LocalDateTime expiredAt = createdAt.plusNanos(expirationMillis * 1_000_000L); // 밀리초 -> 나노초

    Session session = new Session();
    session.setUserAgent(userAgent);
    session.setCustomHeader(customHeader);
    session.setUser(user);
    session.setPlatformType(platformType);
    session.setCreatedAt(createdAt);
    session.setExpiredAt(expiredAt);

    return sessionRepository.save(session);
  }

  public Session updateSession(Session session) {
    return sessionRepository.save(session);
  }

  public void deleteSessionById(UUID sessionId) {
    sessionRepository.deleteById(sessionId);
  }

  public Boolean isSessionExists(UUID sessionId) {
    return sessionRepository.existsById(sessionId);
  }

  public Boolean isSessionExistsByUserIdAndPlatformType(
      UUID userId,
      PlatformType platformType) {

    User user = userRepository.findById(userId).orElse(null);

    if (user == null) {
      return false;
    }

    Session session = sessionRepository
        .findByUserAndPlatformType(user, platformType);

    if (session == null) {
      return false;
    } else {
      return true;
    }
  }

  public Session getSessionById(UUID sessionId) {
    return sessionRepository.findById(sessionId).orElse(null);
  }
}
