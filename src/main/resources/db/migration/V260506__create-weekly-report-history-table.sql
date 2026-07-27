-- Create weekly_report_history table for tracking weekly report email sends
CREATE TABLE weekly_report_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id UUID NOT NULL,
    client_name VARCHAR(255) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    recipient_count INTEGER NOT NULL DEFAULT 0,
    subject VARCHAR(500),
    attachment_name VARCHAR(500),
    total_cameras INTEGER,
    weekly_detection_count BIGINT,
    weekly_self_action_count BIGINT,
    trigger_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT,
    sent_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_weekly_report_history_client FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE CASCADE
);

CREATE INDEX idx_weekly_report_history_client_id ON weekly_report_history(client_id);
CREATE INDEX idx_weekly_report_history_sent_at ON weekly_report_history(sent_at);
CREATE INDEX idx_weekly_report_history_period ON weekly_report_history(period_start, period_end);
CREATE INDEX idx_weekly_report_history_client_sent_at ON weekly_report_history(client_id, sent_at);
CREATE INDEX idx_weekly_report_history_status ON weekly_report_history(status);

COMMENT ON TABLE weekly_report_history IS '주간 리포트 발송 이력 기록 테이블';
COMMENT ON COLUMN weekly_report_history.id IS '이력 ID (UUID)';
COMMENT ON COLUMN weekly_report_history.client_id IS '대상 고객사 ID';
COMMENT ON COLUMN weekly_report_history.client_name IS '발송 시점의 고객사 이름 스냅샷';
COMMENT ON COLUMN weekly_report_history.period_start IS '리포트 집계 시작일';
COMMENT ON COLUMN weekly_report_history.period_end IS '리포트 집계 종료일 (포함)';
COMMENT ON COLUMN weekly_report_history.recipient_count IS '수신자 수 (정규화된 weekly_report_history_recipient 의 행 수와 동일)';
COMMENT ON COLUMN weekly_report_history.subject IS '메일 제목';
COMMENT ON COLUMN weekly_report_history.attachment_name IS '첨부 파일명';
COMMENT ON COLUMN weekly_report_history.total_cameras IS '리포트에 포함된 카메라 수 스냅샷';
COMMENT ON COLUMN weekly_report_history.weekly_detection_count IS '이번 주 탐지 건수 스냅샷 (HITL 기반)';
COMMENT ON COLUMN weekly_report_history.weekly_self_action_count IS '고객 직접 조치 건수 스냅샷';
COMMENT ON COLUMN weekly_report_history.trigger_type IS '발송 트리거 유형 (SCHEDULED/MANUAL_CLIENT/MANUAL_CUSTOM/MANUAL_ALL)';
COMMENT ON COLUMN weekly_report_history.status IS '발송 상태 (SUCCESS/FAILED/SKIPPED)';
COMMENT ON COLUMN weekly_report_history.error_message IS '실패 시 에러 메시지';
COMMENT ON COLUMN weekly_report_history.sent_at IS '발송 시각';
COMMENT ON COLUMN weekly_report_history.created_at IS '레코드 생성 시각';

-- Normalized recipient list per history row
CREATE TABLE weekly_report_history_recipient (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    history_id UUID NOT NULL,
    user_id UUID,
    email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_wrh_recipient_history FOREIGN KEY (history_id) REFERENCES weekly_report_history(id) ON DELETE CASCADE,
    CONSTRAINT fk_wrh_recipient_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX idx_wrh_recipient_history_id ON weekly_report_history_recipient(history_id);
CREATE INDEX idx_wrh_recipient_user_id ON weekly_report_history_recipient(user_id);
CREATE INDEX idx_wrh_recipient_email ON weekly_report_history_recipient(email);

COMMENT ON TABLE weekly_report_history_recipient IS '주간 리포트 발송 이력별 수신자 (정규화)';
COMMENT ON COLUMN weekly_report_history_recipient.id IS '레코드 ID (UUID)';
COMMENT ON COLUMN weekly_report_history_recipient.history_id IS 'weekly_report_history.id 참조';
COMMENT ON COLUMN weekly_report_history_recipient.user_id IS '발송 시점에 매핑된 users.id (등록되지 않은 임의 수신자는 NULL)';
COMMENT ON COLUMN weekly_report_history_recipient.email IS '실제 발송된 이메일 주소 스냅샷';
COMMENT ON COLUMN weekly_report_history_recipient.created_at IS '레코드 생성 시각';
