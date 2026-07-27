package com.alchera.indoor_fire.controller.internal.report;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.dto.report.DeviceResourceStatusListResponseDto;
import com.alchera.indoor_fire.service.report.DeviceResourceStatusService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/report/resource-status")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Device Resource Status (Admin)",
    description = """
        전체 활성 client 의 device 리소스 상태(NORMAL/CAUTION/WARNING) 스냅샷.

        직전 7일 평균 CPU/Memory/Storage 사용률을 Prometheus 에서 즉시 조회해
        ReportStatusCalculator 의 임계값으로 등급을 부여합니다. prometheusJob 이
        설정되지 않은 device 는 결과에서 제외됩니다.

        등급 기준은 주간 리포트와 완전히 동일합니다:
          - WARNING: CPU > 80%, Memory > 85%, Storage > 85%
          - CAUTION: CPU/Memory/Storage 중 하나라도 70% 이상
          - NORMAL : 그 외
        한 device 의 상태 = 세 리소스 중 가장 높은 등급(worst-case wins).
        """
)
public class DeviceResourceStatusController {

  private final DeviceResourceStatusService deviceResourceStatusService;

  @GetMapping
  @Operation(
      summary = "Device 리소스 상태 목록 조회",
      description = """
          모든 활성 client 의 device 별 CPU/Mem/Storage 사용률과 종합 등급을 반환합니다.
          summary 블록에 normal/caution/warning 카운트가 함께 포함됩니다.

          - clientId 미지정 시: 전체 활성 client 대상
          - status 미지정 시: 모든 등급 포함
          """
  )
  @ApiResponse(responseCode = "200", description = "요약 + 디바이스별 항목")
  public ResponseEntity<DeviceResourceStatusListResponseDto> list(
      @RequestParam(required = false)
          @Parameter(description = "특정 client 만 조회") UUID clientId,
      @RequestParam(required = false)
          @Parameter(description = "등급 필터 (normal/caution/warning)") String status) {

    DeviceResourceStatusListResponseDto response =
        deviceResourceStatusService.query(clientId, status);
    return ResponseEntity.ok(response);
  }
}
