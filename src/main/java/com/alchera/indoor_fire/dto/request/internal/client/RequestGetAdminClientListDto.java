package com.alchera.indoor_fire.dto.request.internal.client;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminClientListDto {
  @Schema(description = "페이지 번호", example = "1")
  @NotNull
  private Integer page;

  @Schema(description = "페이지 크기", example = "10")
  @NotNull
  private Integer size;
  
  @Schema(description = "검색 키워드 (description 필드 검색)", example = "서울")
  private String keyword;
}
