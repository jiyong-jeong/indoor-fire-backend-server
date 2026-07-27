package com.alchera.indoor_fire.dto.response.external.camera;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class ResponseGetCameraConfigDto {
  List<Map<String, String>> cameras;
}
