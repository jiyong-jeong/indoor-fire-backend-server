-- Rename account table to device and update all foreign key references
ALTER TABLE account RENAME TO device;

-- Update foreign key column names in related tables
ALTER TABLE camera RENAME COLUMN account_id TO device_id;
ALTER TABLE event RENAME COLUMN account_id TO device_id;
ALTER TABLE api_histories RENAME COLUMN account_id TO device_id;

-- Update any indexes that reference the old column names
-- Note: PostgreSQL automatically updates index names when columns are renamed

-- Update any constraints that might reference account_id (if any exist)
-- Note: Foreign key constraints will automatically reference the new column names

-- ============================================================================
-- ROLLBACK SQL (복귀용 SQL)
-- 아래 SQL을 실행하면 이 마이그레이션을 되돌릴 수 있습니다.
-- ============================================================================
-- ALTER TABLE device RENAME TO account;
-- ALTER TABLE camera RENAME COLUMN device_id TO account_id;
-- ALTER TABLE event RENAME COLUMN device_id TO account_id;
-- ALTER TABLE api_histories RENAME COLUMN device_id TO account_id;
-- ============================================================================