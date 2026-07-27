-- Auto Threshold 적용/변경 이력 테이블 (FSIF-1478)
-- 자동 조정(AUTO) 및 관리자 수동 변경(MANUAL) 모두를 기록한다.
-- 카메라 연결(camera→device→client)이 없을 수 있으므로 device_id/client_id 는 nullable,
-- 이력 보존(무기한)을 위해 원본 삭제 시에도 행을 남기도록 FK 는 ON DELETE SET NULL.
CREATE TABLE auto_threshold_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    camera_id UUID,
    device_id UUID,
    client_id UUID,
    camera_name VARCHAR(255),
    before_threshold DOUBLE PRECISION,
    after_threshold DOUBLE PRECISION NOT NULL,
    change_source VARCHAR(20) NOT NULL,
    reached_max BOOLEAN NOT NULL DEFAULT FALSE,
    adjusted_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_auto_threshold_history_camera FOREIGN KEY (camera_id) REFERENCES camera(id) ON DELETE SET NULL,
    CONSTRAINT fk_auto_threshold_history_device FOREIGN KEY (device_id) REFERENCES device(id) ON DELETE SET NULL,
    CONSTRAINT fk_auto_threshold_history_client FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE SET NULL
);

CREATE INDEX idx_auto_threshold_history_camera_id ON auto_threshold_history(camera_id);
CREATE INDEX idx_auto_threshold_history_client_id ON auto_threshold_history(client_id);
CREATE INDEX idx_auto_threshold_history_adjusted_at ON auto_threshold_history(adjusted_at);
CREATE INDEX idx_auto_threshold_history_change_source ON auto_threshold_history(change_source);
CREATE INDEX idx_auto_threshold_history_client_adjusted_at ON auto_threshold_history(client_id, adjusted_at);

COMMENT ON TABLE auto_threshold_history IS 'Auto Threshold 적용/변경 이력 (자동 조정 + 수동 변경)';
COMMENT ON COLUMN auto_threshold_history.id IS '이력 ID (UUID)';
COMMENT ON COLUMN auto_threshold_history.camera_id IS '대상 카메라 ID (카메라 물리 삭제 시 NULL)';
COMMENT ON COLUMN auto_threshold_history.device_id IS '대상 카메라의 device ID (연결 없거나 삭제 시 NULL)';
COMMENT ON COLUMN auto_threshold_history.client_id IS '대상 카메라의 client ID (연결 없거나 삭제 시 NULL)';
COMMENT ON COLUMN auto_threshold_history.camera_name IS '변경 시점의 카메라 이름 스냅샷';
COMMENT ON COLUMN auto_threshold_history.before_threshold IS '변경 전 threshold 값 (없으면 NULL)';
COMMENT ON COLUMN auto_threshold_history.after_threshold IS '변경 후 threshold 값';
COMMENT ON COLUMN auto_threshold_history.change_source IS '변경 출처 (AUTO=자동 조정 / MANUAL=관리자 수동 변경)';
COMMENT ON COLUMN auto_threshold_history.reached_max IS '변경 후 값이 상한(1.0)에 도달했는지 여부';
COMMENT ON COLUMN auto_threshold_history.adjusted_at IS 'threshold 변경 시점';
COMMENT ON COLUMN auto_threshold_history.created_at IS '레코드 생성 시각';
