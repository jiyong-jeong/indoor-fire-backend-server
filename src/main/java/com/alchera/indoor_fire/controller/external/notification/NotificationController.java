package com.alchera.indoor_fire.controller.external.notification;

import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.entity.UserFirebaseTokens;
import com.alchera.indoor_fire.database.types.DeviceType;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.notification.RequestRegisterFirebaseTokenNotificationDto;
import com.alchera.indoor_fire.dto.request.external.notification.RequestSendFirebasePushNotifiactionAllDto;
import com.alchera.indoor_fire.dto.request.external.notification.RequestSendFirebasePushNotificationByClientDto;
import com.alchera.indoor_fire.dto.request.external.notification.RequestSendFirebasePushNotificationByUserDto;
import com.alchera.indoor_fire.dto.request.external.notification.RequestSendFirebasePushNotificationDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.notification.ResponseRegisterFirebaseTokenNotificationDto;
import com.alchera.indoor_fire.dto.response.external.notification.ResponseSendFirebasePushNotifiactionAllDto;
import com.alchera.indoor_fire.dto.response.external.notification.ResponseSendFirebasePushNotificationByClientDto;
import com.alchera.indoor_fire.dto.response.external.notification.ResponseSendFirebasePushNotificationByUserDto;
import com.alchera.indoor_fire.dto.response.external.notification.ResponseSendFirebasePushNotificationDto;
import com.alchera.indoor_fire.service.firebase.FirebaseService;
import com.alchera.indoor_fire.service.user.UserService;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@Slf4j
public class NotificationController {
  private final FirebaseService firebaseService;
  private final UserService userService;

  public NotificationController(FirebaseService firebaseService, UserService userService) {
    this.firebaseService = firebaseService;
    this.userService = userService;
  }

  @PostMapping("/notification/register")
  public ResponseRegisterFirebaseTokenNotificationDto notificationFirebaseRegister(
      @Valid @RequestBody RequestRegisterFirebaseTokenNotificationDto request,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("register Firebase Token error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    ResponseRegisterFirebaseTokenNotificationDto response = new ResponseRegisterFirebaseTokenNotificationDto();

    UUID tokenId = request.getTokenId();
    UUID userId = request.getUserId();
    String token = request.getToken();
    DeviceType deviceType = request.getDeviceType();

    UserFirebaseTokens userFirebaseTokens = firebaseService.registerUserFirebaseToken(tokenId, userId, token,
        deviceType);

    if (userFirebaseTokens != null) {
      response.setTokenId(userFirebaseTokens.getId());
      response.setUserId(userId);
      response.setToken(token);
      response.setDeviceType(deviceType);
      response.setSuccess(true);
    } else {
      response.setSuccess(false);
    }

    return response;
  }

  @PostMapping("/notification/push")
  public ResponseSendFirebasePushNotificationDto notificationFirebasePush(
      @Valid @RequestBody RequestSendFirebasePushNotificationDto request,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("send Firebase Push Notification error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    String token = request.getToken();
    String title = request.getTitle();
    String body = request.getBody();
    DeviceType deviceType = request.getDeviceType();

    try {
      log.warn("token: {}, title: {}, body: {}, deviceType: {}", token, title, body,
          deviceType);
      firebaseService.sendMessage(token, title, body, null, deviceType);
    } catch (Exception e) {
      log.error(e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    ResponseSendFirebasePushNotificationDto response = new ResponseSendFirebasePushNotificationDto();
    response.setSuccess(true);
    return response;
  }

  @PostMapping("/notification/push-by-user")
  public ResponseSendFirebasePushNotificationByUserDto notificationFirebasePush(
      @Valid @RequestBody RequestSendFirebasePushNotificationByUserDto request, BindingResult bindingResult)
      throws FireScoutError {

    if (bindingResult.hasErrors()) {
      log.error("send Firebase Push Notification error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    ResponseSendFirebasePushNotificationByUserDto response = new ResponseSendFirebasePushNotificationByUserDto();

    UUID userId = request.getUserId();
    List<UserFirebaseTokens> token = firebaseService.getUserToken(userId);

    try {
      for (UserFirebaseTokens t : token) {
        firebaseService.sendMessage(t.getToken(), request.getTitle(), request.getBody(), null, t.getDeviceType());
      }
      response.setSuccess(true);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
    return response;
  }

  @PostMapping("/notification/push-by-client")
  public ResponseSendFirebasePushNotificationByClientDto notificationFirebasePushByClient(
      @Valid @RequestBody RequestSendFirebasePushNotificationByClientDto request, BindingResult bindinResult)
      throws FireScoutError {

    if (bindinResult.hasErrors()) {
      log.error("send Firebase Push Notification error: {}", bindinResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    List<User> users = userService.getUsers(request.getClientId());
    List<String> allTokens = new ArrayList<>();
    for (User user : users) {
      List<UserFirebaseTokens> userTokens = firebaseService.getUserToken(user.getId());
      for (UserFirebaseTokens token : userTokens) {
        allTokens.add(token.getToken());
      }
    }

    try {
      firebaseService.sendMulticastMessage(allTokens, request.getTitle(), request.getBody(), null, null);
    } catch (Exception e) {
      log.error(e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    ResponseSendFirebasePushNotificationByClientDto response = new ResponseSendFirebasePushNotificationByClientDto();
    response.setSuccess(true);
    return response;
  }

  @PostMapping("/notification/push-all")
  public ResponseSendFirebasePushNotifiactionAllDto notificationFirebasePushAll(
      @Valid @RequestBody RequestSendFirebasePushNotifiactionAllDto request, BindingResult bindingResult)
      throws FireScoutError {

    if (bindingResult.hasErrors())
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);

    String title = request.getTitle();
    String body = request.getBody();
    List<UserFirebaseTokens> tokens = firebaseService.getUserTokens();
    List<String> tokenList = tokens.stream().map(UserFirebaseTokens::getToken).toList();
    ResponseSendFirebasePushNotifiactionAllDto response = new ResponseSendFirebasePushNotifiactionAllDto();

    try {
      firebaseService.sendMulticastMessage(tokenList, title, body, null, null);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
    response.setSuccess(true);
    return response;
  }
}