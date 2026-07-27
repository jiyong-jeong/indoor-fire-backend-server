package com.alchera.indoor_fire.dto.request.internal.user;

import java.util.UUID;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminUserListDto {
  @Schema(description = "클라이언트 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull
  private UUID clientId;

  @Schema(description = "페이지 번호", example = "0")
  @NotNull
  private Integer page;

  @Schema(description = "페이지 크기", example = "10")
  @NotNull
  private Integer size;
}
