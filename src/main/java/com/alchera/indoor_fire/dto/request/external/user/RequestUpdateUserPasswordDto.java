package com.alchera.indoor_fire.dto.request.external.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateUserPasswordDto {
  @Schema(description = "Current password", example = "currentPassword123")
  String currentPassword;

  @Schema(description = "새 비밀번호 (8~20자, 영문/숫자/특수문자 조합 필수)", example = "NewPassw0rd!", minLength = 8, maxLength = 20, pattern = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-={}:;\"'<>,.?/]).{8,20}$")
  String newPassword;
}
