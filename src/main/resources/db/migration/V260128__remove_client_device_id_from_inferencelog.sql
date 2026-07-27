-- Remove client_id and device_id columns from inference_log table
ALTER TABLE inference_log 
DROP COLUMN IF EXISTS client_id,
DROP COLUMN IF EXISTS device_id;