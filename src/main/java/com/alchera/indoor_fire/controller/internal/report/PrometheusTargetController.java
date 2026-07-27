package com.alchera.indoor_fire.controller.internal.report;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.dto.report.PrometheusTargetListResponseDto;
import com.alchera.indoor_fire.service.report.PrometheusTargetService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/report/prometheus-targets")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Prometheus Targets (Admin)",
    description = """
        Prometheus 에 등록된 모든 active target 의 status 스냅샷.

        /admin/report/resource-status 는 DB 의 device 에 prometheusJob 이 매핑된
        항목만 다루는 반면, 이 API 는 Prometheus 의 /api/v1/targets 를 그대로 노출해
        DB 등록 여부와 무관하게 모든 job 을 보여준다. DB 매핑이 존재하면 linkedClient/Device
        필드에 정보가 채워지고, 없으면 orphan (Prometheus 에만 존재) target 으로 표시된다.

        각 target 마다 직전 7일 평균 CPU/Mem/Storage 와 종합 등급(normal/caution/warning)
        도 함께 계산되며, 등급 기준은 주간 리포트/DeviceResourceStatus 와 완전히 동일하다:
          - WARNING: CPU > 80%, Memory > 85%, Storage > 85%
          - CAUTION: CPU/Memory/Storage 중 하나라도 70% 이상
          - NORMAL : 그 외 (worst-case wins)
        """
)
public class PrometheusTargetController {

  private final PrometheusTargetService prometheusTargetService;

  @GetMapping
  @Operation(
      summary = "Prometheus target 전체 상태 조회",
      description = """
          Prometheus 의 모든 active target 을 반환한다. summary 에 up/down/unknown 카운트와
          DB 매핑 여부 카운트 (linked/orphan) 가 포함된다.

          - health 미지정 시: 모든 health 상태 포함
          - linked 미지정 시: 매핑/orphan 모두 포함
          - linked=true  → DB device 와 매핑된 target 만
          - linked=false → Prometheus 에만 존재하는 target 만
          """
  )
  @ApiResponse(responseCode = "200", description = "요약 + target 별 항목")
  public ResponseEntity<PrometheusTargetListResponseDto> list(
      @RequestParam(required = false)
          @Parameter(description = "health 필터 (up/down/unknown)") String health,
      @RequestParam(required = false)
          @Parameter(description = "DB device 매핑 여부 필터 (true=매핑된 것, false=orphan)") Boolean linked) {

    PrometheusTargetListResponseDto response =
        prometheusTargetService.query(health, linked);
    return ResponseEntity.ok(response);
  }
}
