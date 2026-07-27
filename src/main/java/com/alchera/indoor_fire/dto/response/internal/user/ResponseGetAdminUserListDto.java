package com.alchera.indoor_fire.dto.response.internal.user;

import java.util.List;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.common.ResultGetUserDto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseGetAdminUserListDto extends BaseResponse {
  private List<ResultGetUserDto> user;

  // pagenation infomation
  private Integer page;
  private Integer size;
  private Integer totalElements;
  private Integer totalPages;
}
