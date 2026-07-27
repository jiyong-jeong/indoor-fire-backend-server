package com.alchera.indoor_fire.dto.response.external.event;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetEventDto extends BaseResponse {
  private List<ResultEventDto> event;

  // pagenation infomation
  private Integer page;
  private Integer size;
  private Integer totalElements;
  private Integer totalPages;
}
