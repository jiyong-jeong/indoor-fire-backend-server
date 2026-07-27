-- Add additional metrics columns to device_monitoring table
ALTER TABLE device_monitoring
    ADD COLUMN total_successful_captures INTEGER,
    ADD COLUMN total_cameras_monitored INTEGER,
    ADD COLUMN total_processed_frames INTEGER,
    ADD COLUMN total_capture_attempts INTEGER,
    ADD COLUMN total_duplicate_images INTEGER,
    ADD COLUMN total_filtered_by_size INTEGER,
    ADD COLUMN avg_filtering_rate NUMERIC(5,2);

-- Add comments for new columns
COMMENT ON COLUMN device_monitoring.total_successful_captures IS '총 성공적인 캡처 수';
COMMENT ON COLUMN device_monitoring.total_cameras_monitored IS '모니터링된 총 카메라 수';
COMMENT ON COLUMN device_monitoring.total_processed_frames IS '처리된 총 프레임 수';
COMMENT ON COLUMN device_monitoring.total_capture_attempts IS '총 캡처 시도 수';
COMMENT ON COLUMN device_monitoring.total_duplicate_images IS '총 중복 이미지 수';
COMMENT ON COLUMN device_monitoring.total_filtered_by_size IS '크기로 필터링된 총 이미지 수';
COMMENT ON COLUMN device_monitoring.avg_filtering_rate IS '평균 필터링 비율 (%)';