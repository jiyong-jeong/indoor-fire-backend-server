-- Device 테이블의 image_capture_interval 컬럼을 초 단위로 사용
-- 기본값을 10초로 설정

-- 기본값을 10초로 설정
UPDATE device 
SET image_capture_interval = 10 
WHERE image_capture_interval IS NULL OR image_capture_interval = 0;

COMMENT ON COLUMN device.image_capture_interval IS '디바이스 추론 간격 (초 단위, 기본값: 10초)';