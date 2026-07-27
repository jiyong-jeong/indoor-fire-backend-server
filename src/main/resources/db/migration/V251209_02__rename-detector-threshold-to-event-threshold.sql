-- Rename detector_threshold column to event_threshold in camera table
ALTER TABLE camera 
RENAME COLUMN detector_threshold TO event_threshold;

-- Add comment to the renamed column
COMMENT ON COLUMN camera.event_threshold IS 'Threshold value for event detection (0.0-1.0)';