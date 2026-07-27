package com.alchera.indoor_fire.dto.response.internal.user;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.types.UserRole;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseUpdateAdminUserDto extends BaseResponse {
  private UUID id;
  private UUID clientId;
  private String name;
  private String description;
  private String email;
  private String phone;
  private UserRole role;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private String loginId;

  public ResponseUpdateAdminUserDto() {
  }

  public ResponseUpdateAdminUserDto(
      User user) {
    this.id = user.getId();
    this.clientId = user.getClient().getId();
    this.name = user.getName();
    this.description = user.getDescription();
    this.email = user.getEmail();
    this.phone = user.getPhone();
    this.role = user.getRole();
    this.createdAt = user.getCreatedAt();
    this.updatedAt = user.getUpdatedAt();
    this.loginId = user.getLoginId();
  }
}
