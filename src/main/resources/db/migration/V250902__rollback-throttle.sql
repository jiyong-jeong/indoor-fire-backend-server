-- =====================================================
-- ROLLBACK: Dynamic Notification Throttle Migration
-- =====================================================
-- Version: 2.0.1 Rollback
-- Date: 2025-08-27
-- WARNING: This will permanently delete data!

BEGIN;

-- =====================================================
-- 1. Remove added column from inference_log table
-- =====================================================

ALTER TABLE inference_log 
DROP COLUMN IF EXISTS passed_event_id;

-- =====================================================
-- 2. Drop passed_event table
-- =====================================================
-- WARNING: This will permanently delete all passed event data!
-- Consider backing up data before running this rollback.

-- Optional: Backup data before dropping (uncomment if needed)
-- CREATE TABLE passed_event_backup AS SELECT * FROM passed_event;

DROP TABLE IF EXISTS passed_event CASCADE;

-- =====================================================
-- 3. Drop notification_throttle table
-- =====================================================
-- WARNING: This will permanently delete all throttle configurations!
-- Consider backing up data before running this rollback.

-- Optional: Backup data before dropping (uncomment if needed)
-- CREATE TABLE notification_throttle_backup AS SELECT * FROM notification_throttle;

DROP TABLE IF EXISTS notification_throttle CASCADE;

COMMIT;

-- =====================================================
-- VERIFICATION QUERIES (commented out)
-- =====================================================

-- Verify tables are dropped
-- SELECT table_name FROM information_schema.tables 
-- WHERE table_schema = 'public' 
-- AND table_name IN ('notification_throttle', 'passed_event');

-- Verify column is removed from inference_log
-- SELECT column_name 
-- FROM information_schema.columns 
-- WHERE table_name = 'inference_log' 
-- AND column_name = 'passed_event_id';

-- =====================================================
-- DATA BACKUP SCRIPT (run before rollback if needed)
-- =====================================================

/*
-- Run this BEFORE the rollback to preserve data:

BEGIN;

-- Backup notification_throttle data
CREATE TABLE notification_throttle_backup_$(date +%Y%m%d_%H%M%S) AS 
SELECT * FROM notification_throttle;

-- Backup passed_event data  
CREATE TABLE passed_event_backup_$(date +%Y%m%d_%H%M%S) AS 
SELECT * FROM passed_event;

-- Backup inference_log passed_event_id values
CREATE TABLE inference_log_passed_event_backup_$(date +%Y%m%d_%H%M%S) AS 
SELECT id, passed_event_id FROM inference_log 
WHERE passed_event_id IS NOT NULL;

COMMIT;

-- Verify backups
SELECT 'notification_throttle_backup' as table_name, COUNT(*) as row_count 
FROM notification_throttle_backup_$(date +%Y%m%d_%H%M%S)
UNION ALL
SELECT 'passed_event_backup' as table_name, COUNT(*) as row_count 
FROM passed_event_backup_$(date +%Y%m%d_%H%M%S)
UNION ALL  
SELECT 'inference_log_passed_event_backup' as table_name, COUNT(*) as row_count 
FROM inference_log_passed_event_backup_$(date +%Y%m%d_%H%M%S);
*/