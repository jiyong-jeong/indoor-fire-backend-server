-- Add boolean columns for commissioning mode, demo mode, and fire alert settings to client table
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

-- Add comments to columns for documentation
COMMENT ON COLUMN client.is_commissioning_mode IS '시운전 모드 활성화 여부 (기본값: false)';
COMMENT ON COLUMN client.is_demo_mode IS '시연 모드 활성화 여부 (기본값: false)';
COMMENT ON COLUMN client.is_fire_alert_enabled IS '화재 알림 활성화 여부 (기본값: true)';