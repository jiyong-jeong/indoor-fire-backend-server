-- Create disconnected_camera table for tracking cameras that are not connected during monitoring
CREATE TABLE disconnected_camera (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_monitoring_id UUID NOT NULL,
    camera_id UUID NOT NULL,
    device_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_disconnected_camera_monitoring FOREIGN KEY (device_monitoring_id) REFERENCES device_monitoring(id) ON DELETE CASCADE,
    CONSTRAINT fk_disconnected_camera_camera FOREIGN KEY (camera_id) REFERENCES camera(id) ON DELETE CASCADE,
    CONSTRAINT fk_disconnected_camera_device FOREIGN KEY (device_id) REFERENCES device(id) ON DELETE CASCADE
);

-- Add indexes for better query performance
CREATE INDEX idx_disconnected_camera_monitoring_id ON disconnected_camera(device_monitoring_id);
CREATE INDEX idx_disconnected_camera_camera_id ON disconnected_camera(camera_id);
CREATE INDEX idx_disconnected_camera_device_id ON disconnected_camera(device_id);
CREATE INDEX idx_disconnected_camera_created_at ON disconnected_camera(created_at);

-- Add comments for documentation
COMMENT ON TABLE disconnected_camera IS '모니터링 시점에 연결되지 않은 카메라 기록 테이블';
COMMENT ON COLUMN disconnected_camera.id IS '레코드 ID (UUID)';
COMMENT ON COLUMN disconnected_camera.device_monitoring_id IS '연관된 모니터링 데이터 ID';
COMMENT ON COLUMN disconnected_camera.camera_id IS '연결되지 않은 카메라 ID';
COMMENT ON COLUMN disconnected_camera.device_id IS '디바이스 ID';
COMMENT ON COLUMN disconnected_camera.created_at IS '기록 생성 시간';