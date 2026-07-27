-- First, convert enum column to varchar to preserve data
ALTER TABLE camera 
ALTER COLUMN type DROP DEFAULT;

ALTER TABLE camera 
ALTER COLUMN type TYPE VARCHAR(50) USING type::text;

-- Update the existing values to new enum values
UPDATE camera 
SET type = 'FISHEYE' 
WHERE type = 'DEWARP';

UPDATE camera 
SET type = 'DEWARPED_FISHEYE' 
WHERE type = 'SPLIT_ROTATE';

-- Drop the old enum type
DROP TYPE IF EXISTS camera_type;

-- Create new enum type with updated values
CREATE TYPE camera_type AS ENUM ('NORMAL', 'FISHEYE', 'DEWARPED_FISHEYE');

-- Convert the column back to use the new enum type
ALTER TABLE camera 
ALTER COLUMN type TYPE camera_type USING type::camera_type;

ALTER TABLE camera 
ALTER COLUMN type SET DEFAULT 'NORMAL';