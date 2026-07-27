-- Create device_monitoring table for storing device performance metrics
CREATE TABLE device_monitoring (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    avg_frame_capture_success_rate NUMERIC(5,2),
    avg_processing_time_ms NUMERIC(10,2),
    camera_disconnected_count INTEGER,
    avg_fire_detection_time_ms NUMERIC(10,2),
    avg_anonymization_time_ms NUMERIC(10,2),
    
    CONSTRAINT fk_device_monitoring_device FOREIGN KEY (device_id) REFERENCES device(id) ON DELETE CASCADE
);

-- Add indexes for better query performance
CREATE INDEX idx_device_monitoring_device_id ON device_monitoring(device_id);
CREATE INDEX idx_device_monitoring_created_at ON device_monitoring(created_at);
CREATE INDEX idx_device_monitoring_device_created_at ON device_monitoring(device_id, created_at);

-- Add comments for documentation
COMMENT ON TABLE device_monitoring IS '디바이스 모니터링 데이터 저장 테이블';
COMMENT ON COLUMN device_monitoring.id IS '모니터링 데이터 ID (UUID)';
COMMENT ON COLUMN device_monitoring.device_id IS '대상 디바이스 ID';
COMMENT ON COLUMN device_monitoring.created_at IS '데이터 수집 시간';
COMMENT ON COLUMN device_monitoring.avg_frame_capture_success_rate IS '하루 평균 프레임 캡쳐 성공률 (%)';
COMMENT ON COLUMN device_monitoring.avg_processing_time_ms IS '하루 평균 처리 시간 (밀리초)';
COMMENT ON COLUMN device_monitoring.camera_disconnected_count IS '카메라 미연결 갯수';
COMMENT ON COLUMN device_monitoring.avg_fire_detection_time_ms IS '하루 동안 평균 화재 감지 처리 시간 (밀리초)';
COMMENT ON COLUMN device_monitoring.avg_anonymization_time_ms IS '하루 동안 평균 비식별화 처리 시간 (밀리초)';