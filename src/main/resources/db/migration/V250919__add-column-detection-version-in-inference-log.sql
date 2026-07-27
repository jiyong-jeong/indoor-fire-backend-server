ALTER TABLE inference_log
ADD COLUMN IF NOT EXISTS detection_api_service_version VARCHAR(100);