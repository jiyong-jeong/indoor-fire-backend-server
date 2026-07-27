-- AI Box → backend `POST /devices/config` 수신 시각.
-- 멀티 인스턴스 환경에서 DB를 진실의 원천으로 두기 위해 컬럼으로 보관.
-- DeviceHeartbeatService 스케줄러가 `now() - timeout` 기준으로 dead AI Box를 FAILED 전이시킴.
ALTER TABLE device
ADD COLUMN last_config_at TIMESTAMP NULL;

COMMENT ON COLUMN device.last_config_at IS 'AI Box가 POST /devices/config 를 마지막으로 보낸 시각 (heartbeat). DeviceHeartbeatService 스케줄러가 timeout 초과 시 connection_status=FAILED 로 전이.';

-- heartbeat 스케줄러의 후보 디바이스 SELECT 성능. NULL은 한번도 보고 안 한 신규 디바이스라 부분 인덱스로 제외.
CREATE INDEX idx_device_last_config_at
    ON device (last_config_at)
    WHERE is_deleted = false AND last_config_at IS NOT NULL;
