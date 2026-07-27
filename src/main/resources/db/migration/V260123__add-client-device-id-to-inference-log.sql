-- Add client_id and device_id columns to inference_log table
ALTER TABLE inference_log 
ADD COLUMN client_id VARCHAR(255),
ADD COLUMN device_id VARCHAR(255);