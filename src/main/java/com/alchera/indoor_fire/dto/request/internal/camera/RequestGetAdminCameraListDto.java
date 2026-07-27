package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.UUID;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestGetAdminCameraListDto {
  // need pagination
  @Schema(description = "클라이언트 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID clientId;

  @Schema(description = "디바이스 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID deviceId;

  @Schema(description = "페이지 번호", example = "1")
  @NotNull
  private Integer page;

  @Schema(description = "페이지 크기", example = "10")
  @NotNull
  private Integer size;
  
  @Schema(description = "카메라 이름 검색", example = "Camera01")
  private String name;

  @Schema(description = "빌딩명 검색", example = "A동")
  private String building;

  @Schema(description = "층수 검색", example = "1층")
  private String floor;

  @Schema(description = "상세 위치 검색", example = "복도")
  private String detail;

  @Schema(description = "정렬 기준 필드 (허용값: createdAt, name). 미지정 시 createdAt", example = "name")
  private String sortBy;

  @Schema(description = "정렬 방향 (ASC, DESC). 미지정 시 DESC", example = "DESC")
  private String sortDirection;
}
