package com.alchera.indoor_fire.dto.response.internal.user;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.types.UserRole;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminUserDto extends BaseResponse {
  @Schema(description = "User ID", example = "uuid")
  private UUID id;

  @Schema(description = "Client ID", example = "uuid")
  private UUID clientId;

  @Schema(description = "Name", example = "name")
  private String name;

  @Schema(description = "Phone", example = "phone")
  private String phone;

  @Schema(description = "Login ID", example = "loginId")
  private String loginId;

  @Schema(description = "Status", example = "true")
  private Boolean status;

  @Schema(description = "Role", example = "role")
  private UserRole role;

  @Schema(description = "Email", example = "email")
  private String email;

  @Schema(description = "Created At", example = "2021-07-01T00:00:00Z")
  private LocalDateTime createdAt;

  @Schema(description = "Updated At", example = "2021-07-01T00:00:00Z")
  private LocalDateTime updatedAt;

  public ResponseGetAdminUserDto(User user) {
    this.id = user.getId();
    this.clientId = user.getClient().getId();
    this.name = user.getName();
    this.phone = user.getPhone();
    this.role = user.getRole();
    this.loginId = user.getLoginId();
    this.status = user.isActive();
    this.email = user.getEmail();
    this.createdAt = user.getCreatedAt();
    this.updatedAt = user.getUpdatedAt();
  }
}
