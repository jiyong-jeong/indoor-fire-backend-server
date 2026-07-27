-- Remove inference_log_id column from hitl table
ALTER TABLE hitl 
DROP COLUMN inference_log_id;

-- Drop the index on inference_log_id as well
DROP INDEX IF EXISTS idx_hitl_inference_log_id;

-- Add hitl_id column to inference_log table (same type as existing event_id column - VARCHAR)
ALTER TABLE inference_log 
ADD COLUMN hitl_id VARCHAR(255);

-- Note: No foreign key constraint for hitl_id since it's VARCHAR type, not UUID
-- hitl_id will store the UUID as a string, similar to event_id

-- Add event_id column to hitl table (nullable)
ALTER TABLE hitl 
ADD COLUMN event_id UUID;

-- Add foreign key constraint for event_id
ALTER TABLE hitl
ADD CONSTRAINT fk_hitl_event
FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE SET NULL;

-- Create index for event_id for better query performance
CREATE INDEX idx_hitl_event_id ON hitl(event_id);