package com.alchera.indoor_fire.dto.response.internal.user;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseCreateAdminTempPasswordToUserDto {
  private String userId;
  private String tempPassword;

  public ResponseCreateAdminTempPasswordToUserDto() {
    // Default constructor
  }

  public ResponseCreateAdminTempPasswordToUserDto(String userId, String tempPassword) {
    this.userId = userId;
    this.tempPassword = tempPassword;
  }
}
