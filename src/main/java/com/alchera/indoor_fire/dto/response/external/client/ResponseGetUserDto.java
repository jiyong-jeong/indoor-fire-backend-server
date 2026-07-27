package com.alchera.indoor_fire.dto.response.external.client;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.types.UserRole;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetUserDto {
  private String loginId;
  private String userName;
  private UserRole userRole;

  public ResponseGetUserDto(User user) {
    this.loginId = user.getLoginId();
    this.userName = user.getName();
    this.userRole = user.getRole();
  }
}
