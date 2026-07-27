-- Add is_deleted column to device table
ALTER TABLE device
ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT false;

-- Rollback SQL (commented out)
-- ALTER TABLE device 
--   DROP COLUMN IF EXISTS is_deleted;