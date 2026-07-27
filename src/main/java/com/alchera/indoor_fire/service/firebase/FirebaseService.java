package com.alchera.indoor_fire.service.firebase;

import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.entity.UserFirebaseTokens;
import com.alchera.indoor_fire.database.repository.UserFirebaseTokensRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.DeviceType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;

import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;

@Service
@Slf4j
public class FirebaseService {

  @Value("${firebase.credential.path}")
  private String credentialPath;

  private final UserFirebaseTokensRepository userFirebaseTokensRepository;
  private final UserRepository userRepository;

  public FirebaseService(UserFirebaseTokensRepository userFirebaseTokensRepository, UserRepository userRepository) {
    this.userFirebaseTokensRepository = userFirebaseTokensRepository;
    this.userRepository = userRepository;
  }

  // Firebase 초기화
  @PostConstruct
  public void initialize() {
    try {
      FileInputStream serviceAccount = new FileInputStream(credentialPath);
      FirebaseOptions options = FirebaseOptions.builder()
          .setCredentials(GoogleCredentials.fromStream(serviceAccount))
          .build();
      FirebaseApp.initializeApp(options);
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

  // 단일 디바이스로 메시지 전송
  public String sendMessage(String token, String title, String body, Map<String, String> data, DeviceType deviceType)
      throws Exception {
    if (deviceType == DeviceType.IOS) {

      // iOS 디바이스에 대한 메시지 전송
      Map<String, Object> soundData = Map.of(
          "critical", 1,
          "name", "alert.mp3",
          "volume", 1.0);

      Message message = Message.builder()
          .setToken(token)
          .setNotification(Notification.builder()
              .setTitle(title)
              .setBody(body)
              .build())
          .putAllData(data != null ? data : Map.of())
          .setApnsConfig(ApnsConfig.builder()
              .putHeader("apns-priority", "10")
              .setAps(Aps.builder()
                  .setMutableContent(true)
                  .putCustomData("sound", soundData)
                  .build())
              .build())
          .build();
      return FirebaseMessaging.getInstance().send(message);
    } else if (deviceType == DeviceType.ANDROID) {
      Map<String, String> finalData = Map.of(
          "title", title,
          "body", body,
          "eventId", data.get("eventId"),
          "building", data.get("building"),
          "floor", data.get("floor"),
          "detail", data.get("detail"));

      Message message = Message.builder()
          .setToken(token)
          .putAllData(finalData)
          .setAndroidConfig(AndroidConfig.builder()
              .setDirectBootOk(true)
              .setPriority(AndroidConfig.Priority.HIGH)
              .build())
          .build();
      return FirebaseMessaging.getInstance().send(message);
    } else {
      Message message = Message.builder()
          .setToken(token)
          .setNotification(Notification.builder()
              .setTitle(title)
              .setBody(body)
              .build())
          .putAllData(data != null ? data : Map.of())
          .build();

      return FirebaseMessaging.getInstance().send(message);
    }
  }

  // 여러 디바이스로 메시지 전송
  public Map<String, Object> sendMulticastMessage(List<String> tokens, String title, String body,
      Map<String, String> data, DeviceType deviceType) throws FirebaseMessagingException {
    List<Message> messages = tokens.stream()
        .map(token -> Message.builder()
            .setToken(token)
            .setNotification(Notification.builder()
                .setTitle(title)
                .setBody(body)
                .build())
            .putAllData(data != null ? data : Map.of())
            .setApnsConfig(ApnsConfig.builder()
                .setAps(Aps.builder().setMutableContent(true).build())
                .build())
            .build())
        .collect(Collectors.toList());

    // 2. sendEach() 호출
    BatchResponse response = FirebaseMessaging.getInstance().sendEach(messages);

    // 3. 결과 처리 (기존 로직과 동일)
    List<String> failedTokens = new ArrayList<>();
    List<String> successTokens = new ArrayList<>();

    for (int i = 0; i < response.getResponses().size(); i++) {
      SendResponse sendResponse = response.getResponses().get(i);
      if (sendResponse.isSuccessful()) {
        successTokens.add(tokens.get(i));
        log.info("Successfully sent to token: {}", tokens.get(i));
      } else {
        failedTokens.add(tokens.get(i));
        log.error("Failed to send to token: {} - {}", tokens.get(i),
            sendResponse.getException().getMessage());
      }
    }

    return Map.of(
        "successCount", response.getSuccessCount(),
        "failureCount", response.getFailureCount(),
        "failedTokens", failedTokens);
  }

  public List<UserFirebaseTokens> getUserTokens() {
    List<UserFirebaseTokens> tokens = new ArrayList<>();
    userFirebaseTokensRepository.findAll().forEach(tokens::add);

    return tokens;
  }

  public List<UserFirebaseTokens> getUserToken(UUID userId) {
    List<UserFirebaseTokens> userFirebaseTokens = userFirebaseTokensRepository.findByUserId(userId);
    return userFirebaseTokens;
  }

  public UserFirebaseTokens registerUserFirebaseToken(
      UUID tokenId,
      UUID userId, String token, DeviceType deviceType) throws FireScoutError {

    UserFirebaseTokens registeredFirebaseToken = null;
    if (tokenId != null) {
      registeredFirebaseToken = userFirebaseTokensRepository.findById(tokenId).orElse(null);
    }

    if (registeredFirebaseToken != null) {
      registeredFirebaseToken.setToken(token);
      registeredFirebaseToken.setUpdatedAt(LocalDateTime.now());
      return userFirebaseTokensRepository.save(registeredFirebaseToken);
    }

    UserFirebaseTokens userFirebaseTokens = new UserFirebaseTokens();
    User user = userRepository.findById(userId).orElse(null);
    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    LocalDateTime now = LocalDateTime.now();
    userFirebaseTokens.setUser(user);
    userFirebaseTokens.setToken(token);
    userFirebaseTokens.setDeviceType(deviceType);
    userFirebaseTokens.setCreatedAt(now);
    userFirebaseTokens.setUpdatedAt(now);
    userFirebaseTokens.setIsActive(true);
    try {
      return userFirebaseTokensRepository.save(userFirebaseTokens);
    } catch (Exception e) {
      log.error(e.getMessage());
      // 250429 front 앱 QA를 위해서 임시 주석처리
      // throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }
    return null;
  }

  public UserFirebaseTokens updateLastUsedAt(UUID id) {
    UserFirebaseTokens userFirebaseTokens = userFirebaseTokensRepository.findById(id).get();
    userFirebaseTokens.setLastUsedAt(LocalDateTime.now());
    return userFirebaseTokensRepository.save(userFirebaseTokens);
  }

  public void updateLastUsedAtAll() {
    userFirebaseTokensRepository.findAll().forEach(userFirebaseTokens -> {
      userFirebaseTokens.setLastUsedAt(LocalDateTime.now());
      userFirebaseTokensRepository.save(userFirebaseTokens);
    });
  }

  public void deleteToken(UUID id) {
    userFirebaseTokensRepository.deleteById(id);
  }
}
