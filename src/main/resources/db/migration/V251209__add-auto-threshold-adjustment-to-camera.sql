-- Add auto threshold adjustment column to camera table
ALTER TABLE camera 
ADD COLUMN IF NOT EXISTS is_auto_threshold_adjustment BOOLEAN NOT NULL DEFAULT FALSE;

-- Add comment to the new column
COMMENT ON COLUMN camera.is_auto_threshold_adjustment IS 'Flag to enable/disable automatic threshold adjustment when events occur';