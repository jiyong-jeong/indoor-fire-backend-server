-- PostgreSQL용 inference_log 테이블에 detection 관련 컬럼 추가
ALTER TABLE inference_log 
ADD COLUMN fire_detections JSONB,
ADD COLUMN smoke_detections JSONB,
ADD COLUMN person_detections JSONB,
ADD COLUMN plate_detections JSONB;

-- PostgreSQL용 컬럼 코멘트 추가 (선택사항)
COMMENT ON COLUMN inference_log.fire_detections IS 'Fire detection results in JSONB format';
COMMENT ON COLUMN inference_log.smoke_detections IS 'Smoke detection results in JSONB format';
COMMENT ON COLUMN inference_log.person_detections IS 'Person detection results in JSONB format';
COMMENT ON COLUMN inference_log.plate_detections IS 'License plate detection results in JSONB format';