package com.alchera.indoor_fire.dto.request.internal.user;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateAdminUserDto {
  @Schema(description = "User ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID id;

  @Schema(description = "User 이름", example = "User1")
  private String name;

  @Schema(description = "User 설명", example = "User1 설명")
  private String description;

  @Schema(description = "User 이메일", example = "이메일")
  private String email;

  @Schema(description = "User 전화번호", example = "전화번호")
  private String phone;

  @Schema(description = "User 역할", example = "ROLE_USER")
  private UserRole role;

  @Schema(description = "User 활성화 여부", example = "true")
  private Boolean isActive;
}
