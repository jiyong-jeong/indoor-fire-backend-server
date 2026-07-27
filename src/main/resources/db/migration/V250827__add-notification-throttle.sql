-- =====================================================
-- Clean Dynamic Notification Throttle Migration
-- =====================================================
-- Version: 2.0.1
-- Date: 2025-08-27
-- No PostgreSQL functions - Pure SQL only

BEGIN;

-- =====================================================
-- 1. Create notification_throttle table
-- =====================================================

CREATE TABLE IF NOT EXISTS notification_throttle (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    client_id UUID NOT NULL,
    max_count INTEGER NOT NULL,
    current_count INTEGER NOT NULL DEFAULT 0,
    interval_seconds INTEGER NOT NULL,
    interval_start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    last_notification_time TIMESTAMP WITHOUT TIME ZONE,
    next_allowed_time TIMESTAMP WITHOUT TIME ZONE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_notification_throttle_client 
        FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE CASCADE,
    
    CONSTRAINT chk_notification_throttle_max_count 
        CHECK (max_count > 0 AND max_count <= 1000),
    CONSTRAINT chk_notification_throttle_interval 
        CHECK (interval_seconds > 0 AND interval_seconds <= 86400),
    CONSTRAINT chk_notification_throttle_current_count 
        CHECK (current_count >= 0 AND current_count <= max_count)
);

-- Create indexes
CREATE INDEX IF NOT EXISTS idx_notification_throttle_client_id 
    ON notification_throttle(client_id);
CREATE INDEX IF NOT EXISTS idx_notification_throttle_active 
    ON notification_throttle(is_active);
CREATE INDEX IF NOT EXISTS idx_notification_throttle_client_active 
    ON notification_throttle(client_id, is_active);
CREATE INDEX IF NOT EXISTS idx_notification_throttle_next_allowed 
    ON notification_throttle(next_allowed_time);
CREATE INDEX IF NOT EXISTS idx_notification_throttle_interval_start 
    ON notification_throttle(interval_start_time);

-- Unique constraint: one active throttle per client
CREATE UNIQUE INDEX IF NOT EXISTS idx_notification_throttle_client_active_unique 
    ON notification_throttle(client_id) WHERE is_active = TRUE;

-- =====================================================
-- 2. Create passed_event table
-- =====================================================

CREATE TABLE IF NOT EXISTS passed_event (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    client_id UUID NOT NULL,
    camera_id UUID NOT NULL,
    event_time TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    image_path TEXT,
    reason TEXT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_passed_event_client 
        FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE CASCADE,
    CONSTRAINT fk_passed_event_camera 
        FOREIGN KEY (camera_id) REFERENCES camera(id) ON DELETE CASCADE
);

-- Create indexes for passed_event
CREATE INDEX IF NOT EXISTS idx_passed_event_client_id 
    ON passed_event(client_id);
CREATE INDEX IF NOT EXISTS idx_passed_event_camera_id 
    ON passed_event(camera_id);
CREATE INDEX IF NOT EXISTS idx_passed_event_event_time 
    ON passed_event(event_time DESC);
CREATE INDEX IF NOT EXISTS idx_passed_event_client_event_time 
    ON passed_event(client_id, event_time DESC);
CREATE INDEX IF NOT EXISTS idx_passed_event_reason 
    ON passed_event(reason);
CREATE INDEX IF NOT EXISTS idx_passed_event_created_at 
    ON passed_event(created_at DESC);

COMMIT;

-- =====================================================
-- VERIFICATION QUERIES (commented out)
-- =====================================================

-- Check table creation
-- SELECT table_name FROM information_schema.tables 
-- WHERE table_schema = 'public' 
-- AND table_name IN ('notification_throttle', 'passed_event');

-- Check indexes
-- SELECT tablename, indexname FROM pg_indexes 
-- WHERE tablename IN ('notification_throttle', 'passed_event');

-- Test basic operations
-- SELECT COUNT(*) FROM notification_throttle;
-- SELECT COUNT(*) FROM passed_event;

-- =====================================================
-- ROLLBACK SQL (commented out)
-- =====================================================

-- DROP TABLE IF EXISTS notification_throttle CASCADE;
-- Note: passed_event may contain important data, be careful when dropping