-- Add lastProcessedAt column to camera table
ALTER TABLE camera 
ADD COLUMN IF NOT EXISTS last_processed_at TIMESTAMP DEFAULT NULL;

-- Add comment for the new column
COMMENT ON COLUMN camera.last_processed_at IS '카메라 데이터가 마지막으로 처리된 시간';