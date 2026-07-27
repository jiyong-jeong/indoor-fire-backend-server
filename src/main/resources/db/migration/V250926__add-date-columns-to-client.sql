-- Add columns if they don't exist, or alter them if they do exist as DATE type
DO $$
BEGIN
    -- aibox_installed_at
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'aibox_installed_at') THEN
        ALTER TABLE client ADD COLUMN aibox_installed_at TIMESTAMP;
    ELSIF EXISTS (SELECT 1 FROM information_schema.columns 
                  WHERE table_name = 'client' AND column_name = 'aibox_installed_at' 
                  AND data_type = 'date') THEN
        ALTER TABLE client ALTER COLUMN aibox_installed_at TYPE TIMESTAMP 
        USING aibox_installed_at::TIMESTAMP;
    END IF;

    -- open_beta_started_at
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'open_beta_started_at') THEN
        ALTER TABLE client ADD COLUMN open_beta_started_at TIMESTAMP;
    ELSIF EXISTS (SELECT 1 FROM information_schema.columns 
                  WHERE table_name = 'client' AND column_name = 'open_beta_started_at' 
                  AND data_type = 'date') THEN
        ALTER TABLE client ALTER COLUMN open_beta_started_at TYPE TIMESTAMP 
        USING open_beta_started_at::TIMESTAMP;
    END IF;

    -- released_at
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'released_at') THEN
        ALTER TABLE client ADD COLUMN released_at TIMESTAMP;
    ELSIF EXISTS (SELECT 1 FROM information_schema.columns 
                  WHERE table_name = 'client' AND column_name = 'released_at' 
                  AND data_type = 'date') THEN
        ALTER TABLE client ALTER COLUMN released_at TYPE TIMESTAMP 
        USING released_at::TIMESTAMP;
    END IF;

    -- monitoring_started_at
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'client' AND column_name = 'monitoring_started_at') THEN
        ALTER TABLE client ADD COLUMN monitoring_started_at TIMESTAMP;
    ELSIF EXISTS (SELECT 1 FROM information_schema.columns 
                  WHERE table_name = 'client' AND column_name = 'monitoring_started_at' 
                  AND data_type = 'date') THEN
        ALTER TABLE client ALTER COLUMN monitoring_started_at TYPE TIMESTAMP 
        USING monitoring_started_at::TIMESTAMP;
    END IF;
END $$;