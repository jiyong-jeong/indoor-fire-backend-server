-- Add isDemoMode column to camera table
ALTER TABLE camera ADD COLUMN IF NOT EXISTS is_demo_mode BOOLEAN NOT NULL DEFAULT FALSE;