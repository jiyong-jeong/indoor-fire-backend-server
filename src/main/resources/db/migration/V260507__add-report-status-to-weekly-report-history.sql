-- Persist the per-report overall status snapshot (NORMAL/CAUTION/WARNING) on each history row
ALTER TABLE weekly_report_history
    ADD COLUMN report_status VARCHAR(20);

CREATE INDEX idx_weekly_report_history_report_status ON weekly_report_history(report_status);

COMMENT ON COLUMN weekly_report_history.report_status IS '리포트 종합 상태 스냅샷 (NORMAL/CAUTION/WARNING) — HW 상태 + 직접 조치 건수 기반';
