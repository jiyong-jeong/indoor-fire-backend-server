package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminClientListDto extends BaseResponse {
  private List<ResultGetAdminClientDto> clients;

  // pagenation infomation
  private Integer page;
  private Integer size;
  private Integer totalElements;
  private Integer totalPages;
}
