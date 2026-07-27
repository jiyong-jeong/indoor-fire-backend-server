-- Remove inference_log_id column from hitl table if exists
ALTER TABLE hitl 
DROP COLUMN IF EXISTS inference_log_id;

-- Drop the index on inference_log_id if exists
DROP INDEX IF EXISTS idx_hitl_inference_log_id;

-- Create hitl_type enum
DO $$ BEGIN
    CREATE TYPE hitl_type AS ENUM ('NORMAL', 'DEMO_MODE');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- Add type column to hitl table (default to NORMAL for existing rows)
ALTER TABLE hitl 
ADD COLUMN type hitl_type NOT NULL DEFAULT 'NORMAL';

-- Create index for type column for better query performance
CREATE INDEX idx_hitl_type ON hitl(type);