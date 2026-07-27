package com.alchera.indoor_fire.controller.external.user;

import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.user.RequestGetUserDto;
import com.alchera.indoor_fire.dto.request.external.user.RequestUpdateUserPasswordDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultGetUserDto;
import com.alchera.indoor_fire.dto.response.external.client.ResponseGetUserDto;
import com.alchera.indoor_fire.dto.response.external.user.ResponseGetUserListDto;
import com.alchera.indoor_fire.dto.response.external.user.ResponseUpdateUserPasswordDto;
import com.alchera.indoor_fire.service.user.UserService;
import com.alchera.indoor_fire.util.password.PasswordGenerator;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@Slf4j
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping("/users/profile")
  public ResponseGetUserDto getUser(
      HttpServletRequest request) throws FireScoutError {
    UUID userId = UUID.fromString(request.getAttribute("userId").toString());

    User user = userService.getUser(userId);

    return new ResponseGetUserDto(user);
  }

  @GetMapping("/users")
  public ResponseGetUserListDto getUser(
      HttpServletRequest request,
      @Valid @ParameterObject RequestGetUserDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    Integer page = dto.getPage();
    Integer size = dto.getSize();

    Page<User> userPage = userService.getUsers(clientId, page, size);

    ResponseGetUserListDto response = new ResponseGetUserListDto();
    List<ResultGetUserDto> resultGetUserDtoList = new ArrayList<>();

    for (User user : userPage) {
      ResultGetUserDto resultGetUserDto = new ResultGetUserDto(user);
      resultGetUserDtoList.add(resultGetUserDto);
    }

    response.setUser(resultGetUserDtoList);
    response.setPage(userPage.getNumber());
    response.setSize(userPage.getSize());
    response.setTotalElements(Integer.parseInt(String.valueOf(userPage.getTotalElements())));
    response.setTotalPages(userPage.getTotalPages());

    return response;
  }

  @PutMapping("/users/password")
  public ResponseUpdateUserPasswordDto updateUserPassword(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateUserPasswordDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID userId = UUID.fromString(request.getAttribute("userId").toString());

    String currentPassword = dto.getCurrentPassword();
    String newPassword = dto.getNewPassword();

    if (currentPassword.equals(newPassword)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    if (!PasswordGenerator.checkPasswordIsCorrect(newPassword)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Boolean result = userService.updateUserPassword(userId, currentPassword, newPassword);

    ResponseUpdateUserPasswordDto response = new ResponseUpdateUserPasswordDto();
    response.setIsUpdated(result);
    return response;
  }

}