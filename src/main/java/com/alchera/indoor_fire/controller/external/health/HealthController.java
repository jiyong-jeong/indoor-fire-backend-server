package com.alchera.indoor_fire.controller.external.health;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Health Check", description = "서비스 상태 확인 API")
public class HealthController {

  @GetMapping("/alchera-health")
  @Operation(
    summary = "서비스 헬스체크",
    description = """
      서비스의 상태를 확인합니다.
      
      **응답:**
      - HTTP 200: 서비스가 정상적으로 동작 중
      
      **용도:**
      - 로드밸런서 헬스체크
      - 서비스 모니터링
      - 서비스 가용성 확인
      """,
    responses = {
      @ApiResponse(responseCode = "200", description = "서비스 정상 동작")
    }
  )
  public ResponseEntity<String> healthCheck() {
    return ResponseEntity.status(HttpStatus.OK).body("OK");
  }
}