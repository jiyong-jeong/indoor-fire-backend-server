package com.alchera.indoor_fire.controller.internal.report;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.types.ReportOverallStatus;
import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.database.types.ReportTriggerType;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryDetailDto;
import com.alchera.indoor_fire.dto.report.WeeklyReportHistoryListResponseDto;
import com.alchera.indoor_fire.service.report.WeeklyReportHistoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/report/weekly/history")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Weekly Report History (Admin)",
    description = """
        주간 리포트 발송 이력 조회용 운영자 API.

        매 발송마다 한 건의 이력이 남으며, 각 이력에는 정규화된 수신자 목록(`weekly_report_history_recipient`)이
        연결되어 있어 어떤 user/email 로 발송되었는지 추적할 수 있습니다.
        """
)
public class WeeklyReportHistoryController {

    private final WeeklyReportHistoryService historyService;

    @GetMapping
    @Operation(
        summary = "주간 리포트 이력 목록 조회",
        description = """
            필터(고객사 ID, 상태, 트리거 유형, 발송 시각 범위)를 조합해 페이지 단위로 조회합니다.
            모든 필터는 선택값이며 미지정 시 전체를 대상으로 합니다. 정렬은 `sentAt DESC` 고정.
            """
    )
    @ApiResponse(responseCode = "200", description = "이력 목록 + 페이지 메타")
    public ResponseEntity<WeeklyReportHistoryListResponseDto> list(
        @RequestParam(required = false)
            @Parameter(description = "고객사 ID 필터") UUID clientId,
        @RequestParam(required = false)
            @Parameter(description = "발송 상태 필터 (SUCCESS/FAILED/SKIPPED)") ReportSendStatus status,
        @RequestParam(required = false)
            @Parameter(description = "트리거 유형 필터 (SCHEDULED/MANUAL_CLIENT/MANUAL_CUSTOM/MANUAL_ALL)")
            ReportTriggerType triggerType,
        @RequestParam(required = false)
            @Parameter(description = "리포트 종합 상태 필터 (NORMAL/CAUTION/WARNING)")
            ReportOverallStatus reportStatus,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            @Parameter(description = "sentAt 시작 (yyyy-MM-dd'T'HH:mm:ss)") LocalDateTime from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            @Parameter(description = "sentAt 종료 (yyyy-MM-dd'T'HH:mm:ss)") LocalDateTime to,
        @RequestParam(defaultValue = "0")
            @Parameter(description = "페이지 (0-based)") int page,
        @RequestParam(defaultValue = "20")
            @Parameter(description = "페이지 크기 (max 200)") int size) {

        WeeklyReportHistoryListResponseDto response =
            historyService.search(clientId, status, triggerType, reportStatus, from, to, page, size);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{historyId}")
    @Operation(
        summary = "주간 리포트 이력 상세 조회",
        description = """
            이력 한 건과 함께 정규화된 수신자 목록(`user_id` + `email`)을 반환합니다.
            `user_id` 가 NULL 이면 발송 시점에 등록 user 와 매칭되지 않은 임의 수신자입니다.
            """
    )
    @ApiResponse(responseCode = "200", description = "이력 상세 + 수신자 목록")
    @ApiResponse(responseCode = "404", description = "해당 이력 없음")
    public ResponseEntity<WeeklyReportHistoryDetailDto> detail(
        @PathVariable @Parameter(description = "이력 ID", required = true) UUID historyId) {

        WeeklyReportHistoryDetailDto detail = historyService.findDetail(historyId);
        if (detail == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(detail);
    }
}
