ALTER TABLE inference_log
ADD COLUMN IF NOT EXISTS passed_event_id TEXT;