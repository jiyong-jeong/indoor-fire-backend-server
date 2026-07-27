package com.alchera.indoor_fire.dto.request.external.camera;

import java.util.UUID;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetCameraListDto {
  // need pagination
  @Schema(description = "계정 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID accountId;

  @Schema(description = "페이지 번호", example = "1")
  @NotNull
  private Integer page;

  @Schema(description = "페이지 크기", example = "10")
  @NotNull
  private Integer size;

  @Schema(description = "정렬 기준 필드 (createdAt, name | cameraName). cameraName은 name의 별칭. 미지정 시 createdAt", example = "createdAt")
  private String sortBy;

  @Schema(description = "정렬 방향 (ASC, DESC). 미지정 시 DESC", example = "DESC")
  private String sortDirection;
}
