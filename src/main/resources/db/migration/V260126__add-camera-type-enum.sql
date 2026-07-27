-- Create enum type for camera types
CREATE TYPE camera_type AS ENUM ('NORMAL', 'DEWARP', 'SPLIT_ROTATE');

-- Add type column to camera table with default value NORMAL
ALTER TABLE camera 
ADD COLUMN type camera_type DEFAULT 'NORMAL' NOT NULL;