package com.alchera.indoor_fire.dto.response.common;

import java.util.List;

import org.springframework.data.domain.Page;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PageResponse<T> extends BaseResponse {
  private List<T> content;
  private int totalPages;
  private long totalElements;
  private int currentPage;
  private int pageSize;
  private boolean first;
  private boolean last;
  
  public PageResponse() {
    super();
  }
  
  public PageResponse(Page<T> page) {
    super();
    this.content = page.getContent();
    this.totalPages = page.getTotalPages();
    this.totalElements = page.getTotalElements();
    this.currentPage = page.getNumber();
    this.pageSize = page.getSize();
    this.first = page.isFirst();
    this.last = page.isLast();
  }
}