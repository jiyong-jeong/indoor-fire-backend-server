-- Add image_capture_interval column to device table
ALTER TABLE device
ADD COLUMN IF NOT EXISTS image_capture_interval INTEGER NOT NULL DEFAULT 10;

-- Rollback SQL (commented out)
-- ALTER TABLE device 
--   DROP CONSTRAINT IF EXISTS check_image_capture_interval,
--   DROP COLUMN IF EXISTS image_capture_interval;