-- Add isCommissioningMode column to inference_log table
ALTER TABLE inference_log 
ADD COLUMN IF NOT EXISTS is_commissioning_mode BOOLEAN NOT NULL DEFAULT FALSE;

-- Add isCommissioningMode column to event table  
ALTER TABLE event
ADD COLUMN IF NOT EXISTS is_commissioning_mode BOOLEAN NOT NULL DEFAULT FALSE;

-- Add comments for the new columns
COMMENT ON COLUMN inference_log.is_commissioning_mode IS '추론 로그 생성 시점의 클라이언트 시운전 모드 상태';
COMMENT ON COLUMN event.is_commissioning_mode IS '이벤트 생성 시점의 클라이언트 시운전 모드 상태';