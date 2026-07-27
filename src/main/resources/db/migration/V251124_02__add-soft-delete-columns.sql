-- Add soft delete columns to all main entities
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