-- Remove existing foreign key constraint for handler_id
ALTER TABLE hitl 
DROP CONSTRAINT IF EXISTS fk_hitl_handler;

-- Remove existing handler_id column
ALTER TABLE hitl 
DROP COLUMN IF EXISTS handler_id;

-- Add new hitl_user_id column that references hitl_users table
ALTER TABLE hitl 
ADD COLUMN hitl_user_id UUID;

-- Add foreign key constraint for hitl_user_id
ALTER TABLE hitl
ADD CONSTRAINT fk_hitl_hitl_user
FOREIGN KEY (hitl_user_id) REFERENCES hitl_users(id) ON DELETE SET NULL;

-- Create index for hitl_user_id for better query performance
CREATE INDEX idx_hitl_hitl_user_id ON hitl(hitl_user_id);