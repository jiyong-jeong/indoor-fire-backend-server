package com.alchera.indoor_fire.service.report;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.alchera.indoor_fire.service.report.WeeklyReportDispatchOutcome.Category;

import lombok.Getter;

/**
 * 주간 리포트 전체 발송 1회 분의 고객사별 결과 집계(FSIF-1437).
 * 발송 종료 후 {@link WeeklyReportSummaryNotifier} 가 이 집계를 Slack 노티로 변환한다.
 */
@Getter
public class WeeklyReportDispatchSummary {

  private final LocalDate startDate;
  private final LocalDate endDate;
  private final List<WeeklyReportDispatchOutcome> outcomes = new ArrayList<>();

  public WeeklyReportDispatchSummary(LocalDate startDate, LocalDate endDate) {
    this.startDate = startDate;
    this.endDate = endDate;
  }

  public void add(WeeklyReportDispatchOutcome outcome) {
    if (outcome != null) {
      outcomes.add(outcome);
    }
  }

  public List<WeeklyReportDispatchOutcome> byCategory(Category category) {
    return outcomes.stream().filter(o -> o.getCategory() == category).toList();
  }

  public int countByCategory(Category category) {
    return (int) outcomes.stream().filter(o -> o.getCategory() == category).count();
  }
}
