package com.alchera.indoor_fire.controller.internal.report;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.types.ReportTriggerType;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.scheduler.WeeklyReportScheduler;
import com.alchera.indoor_fire.service.report.WeeklyReportBuilder;
import com.alchera.indoor_fire.service.report.WeeklyReportEmailService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/report/weekly")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Weekly Report (Admin)",
    description = """
        고객사별 주간 리포트(이벤트/HITL/카메라 가동 통계)를 검수·발송하기 위한 운영자용 API.

        일반적인 사용 흐름:
        1) `GET /preview/{clientId}` 또는 `GET /download/{clientId}` 로 발송 전 내용 검수
        2) 검수 완료 후 `POST /confirm/{clientId}` 로 등록된 수신자에게 메일 발송
        3) 임시 수신자 지정이 필요하면 `POST /confirm/{clientId}/custom-recipients`
        4) 전체 활성 고객사에 일괄 발송이 필요하면 `POST /confirm/all`

        모든 엔드포인트는 `startDate`, `endDate`(ISO yyyy-MM-dd)로 리포트 집계 기간을 지정합니다.
        """
)
public class WeeklyReportController {

    private final WeeklyReportScheduler weeklyReportScheduler;
    private final WeeklyReportBuilder weeklyReportBuilder;
    private final WeeklyReportEmailService weeklyReportEmailService;

    @GetMapping("/download/{clientId}")
    @Operation(
        summary = "주간 리포트 HTML 다운로드",
        description = """
            지정 기간의 주간 리포트를 렌더링한 HTML 파일을 첨부 형식으로 반환합니다.
            브라우저에서 그대로 열어 실제 메일과 동일한 모양으로 검수할 때 사용합니다.
            이메일은 발송되지 않습니다.
            """
    )
    @ApiResponse(responseCode = "200", description = "HTML 파일 (Content-Disposition: attachment)")
    public ResponseEntity<byte[]> download(
        @PathVariable @Parameter(description = "고객사 ID", required = true) UUID clientId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 시작일 (yyyy-MM-dd)", example = "2026-04-20") LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 종료일 (yyyy-MM-dd, 포함)", example = "2026-04-26") LocalDate endDate) throws Exception {

        WeeklyReportDto dto = weeklyReportBuilder.build(clientId, startDate, endDate);
        String html = weeklyReportEmailService.renderHtml(dto);

        String filename = String.format("%s_%s~%s.html", dto.getMeta().getSiteName(), startDate, endDate);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_HTML);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());

        return ResponseEntity.ok().headers(headers).body(html.getBytes());
    }

    @GetMapping("/preview/{clientId}")
    @Operation(
        summary = "주간 리포트 미리보기 (JSON)",
        description = """
            지정 기간의 리포트 데이터를 JSON으로 반환합니다. 이메일은 발송되지 않습니다.
            HTML 렌더링 전 원본 집계 값(이벤트 수, HITL 처리량, 카메라 가동률 등)을 점검하거나,
            프론트엔드/스크립트에서 리포트 데이터를 재가공하고 싶을 때 사용합니다.
            """
    )
    @ApiResponse(responseCode = "200", description = "리포트 데이터")
    public ResponseEntity<WeeklyReportDto> preview(
        @PathVariable @Parameter(description = "고객사 ID", required = true) UUID clientId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 시작일 (yyyy-MM-dd)", example = "2026-04-20") LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 종료일 (yyyy-MM-dd, 포함)", example = "2026-04-26") LocalDate endDate) {

        WeeklyReportDto dto = weeklyReportBuilder.build(clientId, startDate, endDate);
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/confirm/{clientId}")
    @Operation(
        summary = "주간 리포트 발송 확정 (등록 수신자)",
        description = """
            해당 고객사에 등록된 활성 사용자 이메일로 주간 리포트를 즉시 발송합니다.
            preview/download 로 내용 검수가 끝난 뒤 이 엔드포인트로 발송을 확정하세요.

            수신자 목록은 `Client`에 속한 `User` 중 `is_deleted=false` 이고 이메일이 비어있지 않은 사용자입니다.
            특정 수신자에게만 보내고 싶다면 `confirm/{clientId}/custom-recipients` 를 사용하세요.
            """
    )
    @ApiResponse(responseCode = "200", description = "발송 성공 메시지(고객사명 포함)")
    public ResponseEntity<String> confirm(
        @PathVariable @Parameter(description = "고객사 ID", required = true) UUID clientId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 시작일 (yyyy-MM-dd)", example = "2026-04-20") LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 종료일 (yyyy-MM-dd, 포함)", example = "2026-04-26") LocalDate endDate) {

        log.info("Weekly report confirm: clientId={}, period={} ~ {}", clientId, startDate, endDate);
        WeeklyReportDto dto = weeklyReportScheduler.sendReportForClientId(
            clientId, startDate, endDate, null, ReportTriggerType.MANUAL_CLIENT);
        return ResponseEntity.ok("Weekly report sent for " + dto.getMeta().getSiteName());
    }

    @PostMapping("/confirm/{clientId}/custom-recipients")
    @Operation(
        summary = "주간 리포트 발송 확정 (수신자 직접 지정)",
        description = """
            등록된 사용자 메일이 아니라 임의의 수신자 목록으로 발송하고 싶을 때 사용합니다.
            예) 내부 검수자에게만 미리 보내거나, 특정 담당자에게 별도 공유할 때.

            `emails` 는 콤마로 구분된 다중 값 또는 `emails=a@x.com&emails=b@x.com` 형태로 전달합니다.
            지정한 주소들에만 발송되며, 고객사 등록 수신자에게는 발송되지 않습니다.
            """
    )
    @ApiResponse(responseCode = "200", description = "발송 성공 메시지(수신자 목록 포함)")
    public ResponseEntity<String> confirmWithRecipients(
        @PathVariable @Parameter(description = "고객사 ID", required = true) UUID clientId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 시작일 (yyyy-MM-dd)", example = "2026-04-20") LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 종료일 (yyyy-MM-dd, 포함)", example = "2026-04-26") LocalDate endDate,
        @RequestParam @Parameter(description = "수신자 이메일 목록", example = "ops@example.com,qa@example.com", required = true)
            List<String> emails) {

        log.info("Weekly report confirm with custom recipients: clientId={}, emails={}", clientId, emails);
        weeklyReportScheduler.sendReportForClientId(
            clientId, startDate, endDate, emails, ReportTriggerType.MANUAL_CUSTOM);
        return ResponseEntity.ok("Weekly report sent to " + emails);
    }

    @PostMapping("/confirm/all")
    @Operation(
        summary = "전체 활성 고객사 주간 리포트 일괄 발송",
        description = """
            모든 활성(`isActive=true`, `isDeleted=false`) 고객사를 대상으로 주간 리포트를 빌드하고
            각 고객사의 등록 수신자에게 메일을 발송합니다. (`WeeklyReportScheduler.sendReports` 와 동일 로직)

            정기 스케줄과 별개로 운영자가 임의 시점/임의 기간으로 일괄 재발송이 필요할 때 사용합니다.
            한 고객사 발송이 실패해도 다음 고객사 발송은 계속 진행되며, 실패는 서버 로그로 남습니다.
            """
    )
    @ApiResponse(responseCode = "200", description = "트리거 성공 메시지(기간 포함)")
    public ResponseEntity<String> confirmAll(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 시작일 (yyyy-MM-dd)", example = "2026-04-20") LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "리포트 집계 종료일 (yyyy-MM-dd, 포함)", example = "2026-04-26") LocalDate endDate) {

        log.info("Weekly report confirm all: period={} ~ {}", startDate, endDate);
        weeklyReportScheduler.sendReports(startDate, endDate, ReportTriggerType.MANUAL_ALL);
        return ResponseEntity.ok("Weekly report triggered for all clients: " + startDate + " ~ " + endDate);
    }
}
