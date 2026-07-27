-- Add new columns to device table
ALTER TABLE device
ADD COLUMN IF NOT EXISTS access_ip VARCHAR(255),
ADD COLUMN IF NOT EXISTS access_name VARCHAR(255),
ADD COLUMN IF NOT EXISTS access_password VARCHAR(255),
ADD COLUMN IF NOT EXISTS device_working_directory_path VARCHAR(500),
ADD COLUMN IF NOT EXISTS ai_box_version VARCHAR(100),
ADD COLUMN IF NOT EXISTS ai_box_updated_at TIMESTAMP,
ADD COLUMN IF NOT EXISTS detection_api_service_version VARCHAR(100),
ADD COLUMN IF NOT EXISTS detection_api_service_updated_at TIMESTAMP;

-- Create service_target enum type
CREATE TYPE service_target AS ENUM ('AI_BOX', 'DETECTION_API_SERVICE');

-- Create device_update_history table
CREATE TABLE device_update_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  device_id UUID NOT NULL,
  service_target service_target NOT NULL,
  created_at TIMESTAMP DEFAULT now(),
  completed_at TIMESTAMP,
  last_version VARCHAR(100),
  updated_version VARCHAR(100),
  result BOOLEAN,
  description TEXT,
  
  FOREIGN KEY (device_id) REFERENCES device(id) ON DELETE CASCADE
);

-- Rollback SQL (commented out)
-- DROP TABLE IF EXISTS device_update_history;
-- DROP TYPE IF EXISTS service_target;
-- ALTER TABLE device 
--   DROP COLUMN IF EXISTS access_ip,
--   DROP COLUMN IF EXISTS access_name,
--   DROP COLUMN IF EXISTS access_password,
--   DROP COLUMN IF EXISTS device_working_directory_path,
--   DROP COLUMN IF EXISTS ai_box_version,
--   DROP COLUMN IF EXISTS ai_box_updated_at,
--   DROP COLUMN IF EXISTS detection_api_service_version,
--   DROP COLUMN IF EXISTS detection_api_service_updated_at;