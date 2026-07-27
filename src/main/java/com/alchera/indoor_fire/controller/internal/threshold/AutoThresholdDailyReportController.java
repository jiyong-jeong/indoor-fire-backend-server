package com.alchera.indoor_fire.controller.internal.threshold;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.service.threshold.AutoThresholdDailyReportService;
import com.alchera.indoor_fire.util.time.KstTime;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 일일 상승 요약 운영자용 API(FSIF-1478 후속).
 *
 * - {@code GET /preview}: 발송 없이 요약 텍스트만 확인(포맷 검수용)
 * - {@code POST /send}: 설정된 webhook 으로 즉시 1회 발송(정기 스케줄과 별개, 개인 채널 테스트용)
 * date 미지정 시 '전일(KST)' 을 대상으로 한다.
 */
@RestController
@RequestMapping("/admin/camera/threshold/daily-report")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Auto Threshold Summary (Admin)",
    description = "Auto Threshold 일일 상승 요약 미리보기/수동 발송")
public class AutoThresholdDailyReportController {

  private final AutoThresholdDailyReportService autoThresholdDailyReportService;

  @GetMapping("/preview")
  @Operation(summary = "상승 요약 미리보기(발송 없음)",
      description = "지정 KST 날짜의 상승 요약을 Slack 발송 없이 텍스트로 반환합니다. date 미지정 시 전일.")
  public ResponseEntity<String> preview(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
      @Parameter(description = "요약 대상 KST 날짜 (yyyy-MM-dd)", example = "2026-07-20") LocalDate date) {
    LocalDate target = date != null ? date : LocalDate.now(KstTime.KST).minusDays(1);
    return ResponseEntity.ok(autoThresholdDailyReportService.previewText(target));
  }

  @PostMapping("/send")
  @Operation(summary = "상승 요약 즉시 발송",
      description = "지정 KST 날짜의 상승 요약을 설정된 webhook 으로 즉시 발송합니다. date 미지정 시 전일.")
  public ResponseEntity<String> send(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
      @Parameter(description = "요약 대상 KST 날짜 (yyyy-MM-dd)", example = "2026-07-20") LocalDate date) {
    LocalDate target = date != null ? date : LocalDate.now(KstTime.KST).minusDays(1);
    log.info("Auto threshold summary manual send: date={}", target);
    boolean sent = autoThresholdDailyReportService.sendDailySummary(target);
    if (!sent) {
      // 스케줄러와 달리 수동 호출은 실패(전송 오류/webhook 미설정)를 호출자에게 알린다.
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body("발송 실패 또는 webhook 미설정: " + target);
    }
    return ResponseEntity.ok("Auto threshold summary sent for " + target);
  }
}
