package com.alchera.indoor_fire.util.jwt;

import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Session;
import com.alchera.indoor_fire.database.entity.User;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;

import org.springframework.beans.factory.annotation.Value;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.security.Key;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.spec.SecretKeySpec;

@Component
@Slf4j
@Getter
@Setter
public class JwtUtil {
  @Value("${jwt.secret}")
  private String secretString;

  @Value("${jwt.expiration}")
  private String expiration;

  @Value("${jwt.refreshExpiration}")
  private Long refreshExpiration;

  @Value("${jwt.header}")
  private String header;

  private Key secret;

  public void setSecret() {
    byte[] secretBytes = Base64.getDecoder().decode(secretString);
    log.info("secretBytes length: {}", secretBytes.length);
    secret = new SecretKeySpec(secretBytes, 0, secretBytes.length, "HmacSHA256");
  }

  public String generateToken(Session session) {
    User user = session.getUser();
    String userId = user.getId().toString();
    String clientId = user.getClient().getId().toString();
    String sessionId = session.getId().toString();
    // isTempPassword 는 null 이 아니고, empty 이지 않으면 true
    Boolean isTempPassword = user.getTempPassword() != null && !user.getTempPassword().isEmpty();
    LocalDateTime expiredAt = session.getExpiredAt();

    Map<String, Object> claims = new HashMap<>();
    claims.put("userId", userId);
    claims.put("clientId", clientId);
    claims.put("isTempPassword", isTempPassword);
    claims.put("sessionId", sessionId);

    return Jwts.builder()
        .setClaims(claims)
        .setIssuedAt(new Date())
        .setExpiration(expiredAt != null ? java.sql.Timestamp.valueOf(expiredAt) : null)
        .signWith(secret).compact();
  }

  public String generateDeviceToken(Device device) {
    String deviceId = device.getId().toString();
    String clientId = device.getClient().getId().toString();

    Map<String, Object> claims = new HashMap<>();
    claims.put("deviceId", deviceId);
    claims.put("accountId", deviceId);  // Add accountId for backward compatibility (same value as deviceId)
    claims.put("clientId", clientId);

    return Jwts.builder()
        .setClaims(claims)
        .signWith(secret).compact();
  }

  /**
   * Generate account token (deprecated - use generateDeviceToken)
   * @deprecated Use generateDeviceToken instead
   * @param device Device entity (formerly Account entity)
   * @return JWT token with both accountId and deviceId claims
   */
  @Deprecated
  public String generateAccountToken(Device device) {
    // For backward compatibility, delegate to generateDeviceToken
    return generateDeviceToken(device);
  }

  public String generateRefreshToken(User user) {
    String userId = user.getId().toString();
    String clientId = user.getClient().getId().toString();

    Map<String, Object> claims = new HashMap<>();
    claims.put("userId", userId);
    claims.put("clientId", clientId);

    return Jwts.builder()
        .setClaims(claims)
        .setIssuedAt(new Date())
        .setExpiration(new Date(System.currentTimeMillis() + refreshExpiration))
        .signWith(secret).compact();
  }

  public Boolean validateToken(String token) {
    try {
      Jwts.parserBuilder().setSigningKey(secret).build().parseClaimsJws(token);
      return true;
    } catch (ExpiredJwtException e) {
      throw e;
    } catch (Exception e) {
      return false;
    }
  }

  public Map<String, Object> getClaims(String token) {
    return Jwts.parserBuilder().setSigningKey(secret).build().parseClaimsJws(token).getBody();
  }

  public Boolean isTokenExpired(String token) {
    Date expirationDate = Jwts.parserBuilder().setSigningKey(secret).build().parseClaimsJws(token).getBody()
        .getExpiration();
    return expirationDate.before(new Date());
  }

  public String resolveToken(String bearerToken) {
    if (bearerToken != null && bearerToken.startsWith(header)) {
      return bearerToken.substring(7);
    }
    return null;
  }

  public Map<String, Object> extractAllClaims(String token) {
    return Jwts.parserBuilder().setSigningKey(secret).build().parseClaimsJws(token).getBody();
  }
}
