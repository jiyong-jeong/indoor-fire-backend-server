-- Add passed_hitl column to inference_log table
ALTER TABLE inference_log 
ADD COLUMN passed_hitl BOOLEAN NOT NULL DEFAULT FALSE;

-- Create index for better query performance
CREATE INDEX idx_inference_log_passed_hitl ON inference_log(passed_hitl);