package com.alchera.indoor_fire.controller.internal.threshold;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.types.ThresholdChangeSource;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdHistoryListResponseDto;
import com.alchera.indoor_fire.service.threshold.AutoThresholdHistoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 적용/변경 이력 조회용 운영자(admin) API (FSIF-1478).
 * 자동 조정(AUTO)·수동 변경(MANUAL) 이력을 고객사/카메라/출처/기간 필터 + 페이지네이션으로 조회한다.
 */
@RestController
@RequestMapping("/admin/camera/threshold/history")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Auto Threshold History (Admin)",
    description = """
        Auto Threshold 적용/변경 이력 조회용 운영자 API.

        threshold 가 자동(AUTO) 또는 수동(MANUAL)으로 변경될 때마다 한 건의 이력이 남으며,
        각 이력에는 변경 전/후 값과 대상 카메라 식별 정보(camera/device/client UUID)가 저장됩니다.
        """
)
public class AutoThresholdHistoryController {

  private final AutoThresholdHistoryService historyService;

  @GetMapping
  @Operation(
      summary = "Auto Threshold 이력 목록 조회",
      description = """
          필터(고객사 ID, 카메라 ID, 변경 출처, 변경 시각 범위)를 조합해 페이지 단위로 조회합니다.
          모든 필터는 선택값이며 미지정 시 전체를 대상으로 합니다. 정렬은 `adjustedAt DESC` 고정.
          """
  )
  @ApiResponse(responseCode = "200", description = "이력 목록 + 페이지 메타")
  public ResponseEntity<AutoThresholdHistoryListResponseDto> list(
      @RequestParam(required = false)
          @Parameter(description = "고객사 ID 필터") UUID clientId,
      @RequestParam(required = false)
          @Parameter(description = "카메라 ID 필터") UUID cameraId,
      @RequestParam(required = false)
          @Parameter(description = "변경 출처 필터 (AUTO/MANUAL)") ThresholdChangeSource changeSource,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          @Parameter(description = "adjustedAt 시작 (yyyy-MM-dd'T'HH:mm:ss)") LocalDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          @Parameter(description = "adjustedAt 종료 (yyyy-MM-dd'T'HH:mm:ss)") LocalDateTime to,
      @RequestParam(defaultValue = "0")
          @Parameter(description = "페이지 (0-based)") int page,
      @RequestParam(defaultValue = "20")
          @Parameter(description = "페이지 크기 (max 200)") int size) {

    AutoThresholdHistoryListResponseDto response =
        historyService.search(clientId, cameraId, changeSource, from, to, page, size);
    return ResponseEntity.ok(response);
  }
}
