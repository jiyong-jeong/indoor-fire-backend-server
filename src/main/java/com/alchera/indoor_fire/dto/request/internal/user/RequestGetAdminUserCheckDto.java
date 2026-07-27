package com.alchera.indoor_fire.dto.request.internal.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminUserCheckDto {
  @Schema(description = "User loginId", example = "로그인 아이디")
  String loginId;
}
