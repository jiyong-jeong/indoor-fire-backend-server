-- Create customer type enum
CREATE TYPE customer_type AS ENUM ('GENERAL', 'SPECIAL_CARE');

-- Add customer_type column to client table
ALTER TABLE client 
ADD COLUMN customer_type customer_type NOT NULL DEFAULT 'GENERAL';

-- Create index for better query performance
CREATE INDEX idx_client_customer_type ON client(customer_type);

-- Create HITL status enum
CREATE TYPE hitl_status AS ENUM ('PENDING', 'FALSE_ALARMS', 'CONFIRMED');

-- Create HITL table
CREATE TABLE hitl (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  status hitl_status NOT NULL DEFAULT 'PENDING',
  camera_id UUID NOT NULL,
  detected_at TIMESTAMP NOT NULL,
  processed_at TIMESTAMP,
  created_at TIMESTAMP DEFAULT now(),
  detect_image_path VARCHAR(255),
  handler_id UUID,
  inference_log_id UUID,

  FOREIGN KEY (camera_id) REFERENCES camera(id) ON DELETE CASCADE,
  FOREIGN KEY (handler_id) REFERENCES users(id) ON DELETE SET NULL
);

-- Create indexes for better query performance
CREATE INDEX idx_hitl_status ON hitl(status);
CREATE INDEX idx_hitl_camera_id ON hitl(camera_id);
CREATE INDEX idx_hitl_detected_at ON hitl(detected_at);
CREATE INDEX idx_hitl_handler_id ON hitl(handler_id);
CREATE INDEX idx_hitl_inference_log_id ON hitl(inference_log_id);