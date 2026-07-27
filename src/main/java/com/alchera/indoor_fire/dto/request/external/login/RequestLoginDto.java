package com.alchera.indoor_fire.dto.request.external.login;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestLoginDto {
  @NotNull
  @Schema(description = "고객사명", example = "고객사명")
  // @ValidName
  private String clientName;

  @NotNull
  @Schema(description = "로그인 아이디", example = "로그인 아이디")
  private String loginId;

  @NotNull
  @Schema(description = "비밀번호", example = "비밀번호")
  private String password;
}
