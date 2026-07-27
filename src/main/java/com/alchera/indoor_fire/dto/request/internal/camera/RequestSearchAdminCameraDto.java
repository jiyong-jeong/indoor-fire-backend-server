package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSearchAdminCameraDto {
  @NotNull
  private UUID clientId;

  private String name; // 카메라 이름으로 검색
  private String building; // 빌딩명으로 검색
  private String floor; // 층수로 검색
  private String detail; // 상세 위치로 검색

  private int page = 0;
  private int size = 20;
}
