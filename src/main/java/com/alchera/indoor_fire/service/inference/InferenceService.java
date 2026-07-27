package com.alchera.indoor_fire.service.inference;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.inferenece.InferenceResponse;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class InferenceService {
  @Value("${service.inference.server.url}")
  private String inferenceServerUrl;

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  public InferenceService(
      @Qualifier("inferenceRestTemplate") RestTemplate restTemplate, ObjectMapper objectMapper) {
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  @PostConstruct
  public void initialize() {
    log.info("InferenceService initialized, inferenceServerUrl: {}", inferenceServerUrl);
  }

  public InferenceResponse performInference(MultipartFile file) throws FireScoutError {
    // 파일과 데이터 설정
    try {
      MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
      body.add("file", new MultipartInputStreamFileResource(file.getInputStream(), file.getOriginalFilename()));

      // 헤더 설정
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.MULTIPART_FORM_DATA);

      // 요청 엔티티 생성
      HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

      // 서버 요청 수행
      ResponseEntity<String> response = restTemplate.postForEntity(inferenceServerUrl, requestEntity, String.class);

      // 응답 데이터를 객체로 매핑
      return objectMapper.readValue(response.getBody(), InferenceResponse.class);
    } catch (Exception e) {
      log.error("Inference failed", e);
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  public InferenceResponse isFireDetected(MultipartFile file) throws FireScoutError {
    log.warn("isFireDetected called with file: {}", file.getOriginalFilename());
    InferenceResponse response = performInference(file);
    log.warn("Inference response: {}", response);
    return response;
  }
}
