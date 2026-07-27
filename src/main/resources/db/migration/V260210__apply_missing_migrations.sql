-- ================================================================
-- Migration: V260210__apply_missing_migrations
-- Description: 프로덕션 및 QA에 누락된 마이그레이션 통합 적용 (IF NOT EXISTS로 안전하게 처리)
-- Date: 2026-02-10
-- Note: 이미 적용된 환경에서도 안전하게 실행 가능
-- ================================================================

-- ================================================================
-- V251020__add-image-capture-interval-to-device
-- ================================================================
ALTER TABLE device
ADD COLUMN IF NOT EXISTS image_capture_interval INTEGER NOT NULL DEFAULT 10;

-- ================================================================
-- V251020_02__add-is-deleted-to-device
-- ================================================================
ALTER TABLE device
ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT false;

-- ================================================================
-- V251124__add-mode-and-alert-columns-to-client
-- ================================================================
DO $$
BEGIN
    -- is_commissioning_mode: 시운전 모드
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'is_commissioning_mode') THEN
        ALTER TABLE client ADD COLUMN is_commissioning_mode BOOLEAN NOT NULL DEFAULT false;
    END IF;

    -- is_demo_mode: 시연 모드
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'is_demo_mode') THEN
        ALTER TABLE client ADD COLUMN is_demo_mode BOOLEAN NOT NULL DEFAULT false;
    END IF;

    -- is_fire_alert_enabled: 화재 알림 활성화
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'is_fire_alert_enabled') THEN
        ALTER TABLE client ADD COLUMN is_fire_alert_enabled BOOLEAN NOT NULL DEFAULT true;
    END IF;
END $$;

COMMENT ON COLUMN client.is_commissioning_mode IS '시운전 모드 활성화 여부 (기본값: false)';
COMMENT ON COLUMN client.is_demo_mode IS '시연 모드 활성화 여부 (기본값: false)';
COMMENT ON COLUMN client.is_fire_alert_enabled IS '화재 알림 활성화 여부 (기본값: true)';

-- ================================================================
-- V251124_02__add-soft-delete-columns
-- ================================================================
DO $$
BEGIN
    -- Add isDeleted and deletedAt to client table
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'is_deleted') THEN
        ALTER TABLE client ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT false;
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'deleted_at') THEN
        ALTER TABLE client ADD COLUMN deleted_at TIMESTAMP;
    END IF;

    -- Add deletedAt to device table (is_deleted already exists)
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'device' AND column_name = 'deleted_at') THEN
        ALTER TABLE device ADD COLUMN deleted_at TIMESTAMP;
    END IF;
    
    -- Ensure device.is_deleted has default value
    ALTER TABLE device ALTER COLUMN is_deleted SET DEFAULT false;

    -- Add isDeleted and deletedAt to camera table  
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'camera' AND column_name = 'is_deleted') THEN
        ALTER TABLE camera ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT false;
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'camera' AND column_name = 'deleted_at') THEN
        ALTER TABLE camera ADD COLUMN deleted_at TIMESTAMP;
    END IF;

    -- Add isDeleted and deletedAt to users table
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'users' AND column_name = 'is_deleted') THEN
        ALTER TABLE users ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT false;
    END IF;
    
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'users' AND column_name = 'deleted_at') THEN
        ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP;
    END IF;
END $$;

-- Add indexes for better performance on soft delete queries
CREATE INDEX IF NOT EXISTS idx_client_is_deleted ON client(is_deleted);
CREATE INDEX IF NOT EXISTS idx_device_is_deleted ON device(is_deleted);  
CREATE INDEX IF NOT EXISTS idx_camera_is_deleted ON camera(is_deleted);
CREATE INDEX IF NOT EXISTS idx_users_is_deleted ON users(is_deleted);

-- Add comments to columns for documentation
COMMENT ON COLUMN client.is_deleted IS '소프트 삭제 여부 (기본값: false)';
COMMENT ON COLUMN client.deleted_at IS '삭제 일시';
COMMENT ON COLUMN device.deleted_at IS '삭제 일시';
COMMENT ON COLUMN camera.is_deleted IS '소프트 삭제 여부 (기본값: false)';
COMMENT ON COLUMN camera.deleted_at IS '삭제 일시';
COMMENT ON COLUMN users.is_deleted IS '소프트 삭제 여부 (기본값: false)';
COMMENT ON COLUMN users.deleted_at IS '삭제 일시';

-- ================================================================
-- V251124_03__add-is-visible-to-event
-- ================================================================
ALTER TABLE event
ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN event.is_visible IS '이벤트 노출 여부 (false: 고객에게 노출하지 않음, true: 정상 노출)';

-- 기존 데이터에 대해 기본값 설정
UPDATE event SET is_visible = TRUE WHERE is_visible IS NULL;

-- 인덱스 추가 (노출 가능한 이벤트만 빠르게 조회하기 위함)
CREATE INDEX IF NOT EXISTS idx_event_is_visible ON event(is_visible) WHERE is_visible = TRUE;

-- ================================================================
-- V251124_04__add-interval-ms-to-device
-- ================================================================
-- Device 테이블의 image_capture_interval 컬럼을 초 단위로 사용
-- 기본값을 10초로 설정
UPDATE device 
SET image_capture_interval = 10 
WHERE image_capture_interval IS NULL OR image_capture_interval = 0;

COMMENT ON COLUMN device.image_capture_interval IS '디바이스 추론 간격 (초 단위, 기본값: 10초)';

-- ================================================================
-- V251201__add-is-demo-mode-to-camera
-- ================================================================
ALTER TABLE camera ADD COLUMN IF NOT EXISTS is_demo_mode BOOLEAN NOT NULL DEFAULT FALSE;

-- ================================================================
-- V251201_002__add-last-processed-at-to-camera
-- ================================================================
ALTER TABLE camera 
ADD COLUMN IF NOT EXISTS last_processed_at TIMESTAMP DEFAULT NULL;

COMMENT ON COLUMN camera.last_processed_at IS '카메라 데이터가 마지막으로 처리된 시간';

-- ================================================================
-- V251201_003__add-is-commissioning-mode-to-inferencelog-and-event
-- ================================================================
ALTER TABLE inference_log 
ADD COLUMN IF NOT EXISTS is_commissioning_mode BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE event
ADD COLUMN IF NOT EXISTS is_commissioning_mode BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN inference_log.is_commissioning_mode IS '추론 로그 생성 시점의 클라이언트 시운전 모드 상태';
COMMENT ON COLUMN event.is_commissioning_mode IS '이벤트 생성 시점의 클라이언트 시운전 모드 상태';

-- ================================================================
-- V251201_004__increase-access-password-length
-- ================================================================
ALTER TABLE device 
ALTER COLUMN access_password TYPE VARCHAR(500);

COMMENT ON COLUMN device.access_password IS '디바이스 접근 패스워드 (AES 암호화 저장)';

-- ================================================================
-- V251203__add-zipcode-to-client
-- ================================================================
ALTER TABLE client ADD COLUMN IF NOT EXISTS zip_code VARCHAR(5);

-- Update existing clients with zip_code extracted from name
-- Name format: A{zipCode}{clientCount}
-- Example: A123454 -> zipCode = 12345, count = 4
UPDATE client 
SET zip_code = SUBSTRING(name, 2, 5)
WHERE name LIKE 'A%' 
  AND LENGTH(name) > 6 
  AND SUBSTRING(name, 2, 5) ~ '^[0-9]{5}$';

-- For any remaining clients without zip_code (safety fallback)
UPDATE client 
SET zip_code = '00000'
WHERE zip_code IS NULL;

-- ================================================================
-- V251218__create-device-monitoring-table
-- ================================================================
-- QA, Prod 모두 누락
CREATE TABLE IF NOT EXISTS device_monitoring (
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
CREATE INDEX IF NOT EXISTS idx_device_monitoring_device_id ON device_monitoring(device_id);
CREATE INDEX IF NOT EXISTS idx_device_monitoring_created_at ON device_monitoring(created_at);
CREATE INDEX IF NOT EXISTS idx_device_monitoring_device_created_at ON device_monitoring(device_id, created_at);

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

-- ================================================================
-- V251222__add-connection-status-to-device
-- ================================================================
-- QA, Prod 모두 누락
-- Create connection_status enum type (IF NOT EXISTS 처리)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'connection_status') THEN
        CREATE TYPE connection_status AS ENUM ('CONNECTED', 'FAILED', 'UNKNOWN');
    END IF;
END $$;

-- Add connection_status column to device table
ALTER TABLE device
ADD COLUMN IF NOT EXISTS connection_status connection_status NOT NULL DEFAULT 'UNKNOWN';

-- Add index for better query performance  
CREATE INDEX IF NOT EXISTS idx_device_connection_status ON device(connection_status);

-- Add comment for documentation
COMMENT ON COLUMN device.connection_status IS '디바이스 연결 상태 (CONNECTED: 정상 접속됨, FAILED: 연결 실패, UNKNOWN: 상태 판단 불가)';

-- ================================================================
-- V260113__add-additional-metrics-to-device-monitoring
-- ================================================================
-- QA, Prod 모두 누락
ALTER TABLE device_monitoring
    ADD COLUMN IF NOT EXISTS total_successful_captures INTEGER,
    ADD COLUMN IF NOT EXISTS total_cameras_monitored INTEGER,
    ADD COLUMN IF NOT EXISTS total_processed_frames INTEGER,
    ADD COLUMN IF NOT EXISTS total_capture_attempts INTEGER,
    ADD COLUMN IF NOT EXISTS total_duplicate_images INTEGER,
    ADD COLUMN IF NOT EXISTS total_filtered_by_size INTEGER,
    ADD COLUMN IF NOT EXISTS avg_filtering_rate NUMERIC(5,2);

-- Add comments for new columns
COMMENT ON COLUMN device_monitoring.total_successful_captures IS '총 성공적인 캡처 수';
COMMENT ON COLUMN device_monitoring.total_cameras_monitored IS '모니터링된 총 카메라 수';
COMMENT ON COLUMN device_monitoring.total_processed_frames IS '처리된 총 프레임 수';
COMMENT ON COLUMN device_monitoring.total_capture_attempts IS '총 캡처 시도 수';
COMMENT ON COLUMN device_monitoring.total_duplicate_images IS '총 중복 이미지 수';
COMMENT ON COLUMN device_monitoring.total_filtered_by_size IS '크기로 필터링된 총 이미지 수';
COMMENT ON COLUMN device_monitoring.avg_filtering_rate IS '평균 필터링 비율 (%)';

-- ================================================================
-- V260114__create-disconnected-camera-table
-- ================================================================
-- QA, Prod 모두 누락
CREATE TABLE IF NOT EXISTS disconnected_camera (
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
CREATE INDEX IF NOT EXISTS idx_disconnected_camera_monitoring_id ON disconnected_camera(device_monitoring_id);
CREATE INDEX IF NOT EXISTS idx_disconnected_camera_camera_id ON disconnected_camera(camera_id);
CREATE INDEX IF NOT EXISTS idx_disconnected_camera_device_id ON disconnected_camera(device_id);
CREATE INDEX IF NOT EXISTS idx_disconnected_camera_created_at ON disconnected_camera(created_at);

-- Add comments for documentation
COMMENT ON TABLE disconnected_camera IS '모니터링 시점에 연결되지 않은 카메라 기록 테이블';
COMMENT ON COLUMN disconnected_camera.id IS '레코드 ID (UUID)';
COMMENT ON COLUMN disconnected_camera.device_monitoring_id IS '연관된 모니터링 데이터 ID';
COMMENT ON COLUMN disconnected_camera.camera_id IS '연결되지 않은 카메라 ID';
COMMENT ON COLUMN disconnected_camera.device_id IS '디바이스 ID';
COMMENT ON COLUMN disconnected_camera.created_at IS '기록 생성 시간';

-- ================================================================
-- V260209__update_deleted_entities_status_and_active
-- ================================================================
-- QA, Prod 모두 누락
-- 마이그레이션: 소프트 삭제된 엔티티들의 status와 isActive 필드 업데이트
-- 설명: isDeleted=true인 모든 엔티티에 대해 status=false 및/또는 isActive=false로 설정
-- 관련된 하위 엔티티들도 함께 캐스케이드 업데이트 처리

-- 삭제된 클라이언트: isActive를 false로 설정
UPDATE client 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 삭제된 디바이스: isActive를 false로 설정
UPDATE device 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 삭제된 카메라: status와 isActive 모두 false로 설정
UPDATE camera 
SET status = false, 
    is_active = false 
WHERE is_deleted = true AND (status = true OR is_active = true);

-- 삭제된 사용자: isActive를 false로 설정
UPDATE users 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 관련 엔티티 캐스케이드 업데이트
-- 클라이언트가 삭제되면 관련된 디바이스, 카메라, 사용자도 업데이트

-- 삭제된 클라이언트에 속한 디바이스 업데이트
UPDATE device d
SET is_active = false
FROM client c
WHERE d.client_id = c.id 
  AND c.is_deleted = true 
  AND d.is_active = true;

-- 삭제된 클라이언트의 디바이스에 속한 카메라 업데이트
UPDATE camera cam
SET status = false, 
    is_active = false
FROM device d
INNER JOIN client c ON d.client_id = c.id
WHERE cam.device_id = d.id 
  AND c.is_deleted = true 
  AND (cam.status = true OR cam.is_active = true);

-- 삭제된 클라이언트에 속한 사용자 업데이트
UPDATE users u
SET is_active = false
FROM client c
WHERE u.client_id = c.id 
  AND c.is_deleted = true 
  AND u.is_active = true;

-- 디바이스가 삭제되면 해당 카메라들도 업데이트
UPDATE camera cam
SET status = false, 
    is_active = false
FROM device d
WHERE cam.device_id = d.id 
  AND d.is_deleted = true 
  AND (cam.status = true OR cam.is_active = true);

-- 업데이트 결과 로깅
DO $$
DECLARE
    updated_clients INTEGER;
    updated_devices INTEGER;
    updated_cameras INTEGER;
    updated_users INTEGER;
BEGIN
    -- 업데이트된 레코드 수 카운트
    SELECT COUNT(*) INTO updated_clients FROM client WHERE is_deleted = true AND is_active = false;
    SELECT COUNT(*) INTO updated_devices FROM device WHERE is_deleted = true AND is_active = false;
    SELECT COUNT(*) INTO updated_cameras FROM camera WHERE is_deleted = true AND status = false AND is_active = false;
    SELECT COUNT(*) INTO updated_users FROM users WHERE is_deleted = true AND is_active = false;
    
    -- 결과 로깅
    RAISE NOTICE '마이그레이션 완료:';
    RAISE NOTICE '  - 삭제된 클라이언트 % 건 업데이트', updated_clients;
    RAISE NOTICE '  - 삭제된 디바이스 % 건 업데이트', updated_devices;
    RAISE NOTICE '  - 삭제된 카메라 % 건 업데이트', updated_cameras;
    RAISE NOTICE '  - 삭제된 사용자 % 건 업데이트', updated_users;
END $$;