-- Create connection_status enum type
CREATE TYPE connection_status AS ENUM ('CONNECTED', 'FAILED', 'UNKNOWN');

-- Add connection_status column to device table
ALTER TABLE device
ADD COLUMN connection_status connection_status NOT NULL DEFAULT 'UNKNOWN';

-- Add index for better query performance
CREATE INDEX idx_device_connection_status ON device(connection_status);

-- Add comment for documentation
COMMENT ON COLUMN device.connection_status IS '디바이스 연결 상태 (CONNECTED: 정상 접속됨, FAILED: 연결 실패, UNKNOWN: 상태 판단 불가)';