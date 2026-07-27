package com.alchera.indoor_fire.database.types;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@JsonDeserialize(using = DetectionDeserializer.class)
public class Detection {

  private Float confidence;
  private Float x1;
  private Float y1;
  private Float x2;
  private Float y2;
  private String label;

  // 추가적인 메타데이터가 필요한 경우를 위한 필드들
  private Integer classId;
  private Float area;

}