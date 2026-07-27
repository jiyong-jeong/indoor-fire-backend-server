-- timestamp 인덱스 추가 마이그레이션 (성능 개선용)

-- 핵심 복합 인덱스 (시간 범위 + event_id 필터)
CREATE INDEX IF NOT EXISTS idx_il_timestamp_event
ON inference_log(capture_start_timestamp, event_id)
WHERE event_id IS NOT NULL AND event_id != '';

-- 시간 범위 + confidence 쿼리용
CREATE INDEX IF NOT EXISTS idx_il_timestamp_confidence
ON inference_log(capture_start_timestamp)
WHERE (smoke_confidence_ai_box >= 0.1 OR fire_confidence_ai_box >= 0.1);

-- 시간 범위 + VLM 통과 쿼리용
CREATE INDEX IF NOT EXISTS idx_il_timestamp_fire_detected
ON inference_log(capture_start_timestamp, fire_detected)
WHERE fire_detected = true;

-- camera JOIN 최적화
CREATE INDEX IF NOT EXISTS idx_il_camera_uuid
ON inference_log(camera_uuid);

-- ============================================
-- 롤백 스크립트 (필요시 사용)
-- ============================================
-- -- 인덱스 삭제
-- DROP INDEX IF EXISTS idx_il_timestamp_event;
-- DROP INDEX IF EXISTS idx_il_timestamp_confidence;
-- DROP INDEX IF EXISTS idx_il_timestamp_fire_detected;
-- DROP INDEX IF EXISTS idx_il_camera_uuid;
-- ============================================