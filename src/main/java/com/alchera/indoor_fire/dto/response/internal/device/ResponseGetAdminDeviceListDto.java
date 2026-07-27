package com.alchera.indoor_fire.dto.response.internal.device;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminDeviceListDto extends BaseResponse {
  
  @Schema(description = "현재 페이지 번호")
  private Integer page;
  
  @Schema(description = "페이지 크기")
  private Integer size;
  
  @Schema(description = "전체 요소 개수")
  private Integer totalElements;
  
  @Schema(description = "전체 페이지 수")
  private Integer totalPages;
  
  @Schema(description = "디바이스 목록")
  private List<ResultGetAdminDeviceDto> devices;

  public ResponseGetAdminDeviceListDto() {
  }
}