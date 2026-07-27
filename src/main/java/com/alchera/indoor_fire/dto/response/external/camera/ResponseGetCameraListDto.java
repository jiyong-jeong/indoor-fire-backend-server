package com.alchera.indoor_fire.dto.response.external.camera;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.common.ResultCameraDto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetCameraListDto extends BaseResponse {
  private List<ResultCameraDto> camera;

  // pagenation infomation
  private Integer page;
  private Integer size;
  private Integer totalElements;
  private Integer totalPages;
}
