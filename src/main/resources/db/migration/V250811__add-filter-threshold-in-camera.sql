-- camera 테이블에 필터 임계값 컬럼 추가
ALTER TABLE camera
ADD COLUMN IF NOT EXISTS detector_threshold FLOAT NOT NULL DEFAULT 0.1;

-- inference_log 테이블에 필터 임계값 컬럼 추가
ALTER TABLE inference_log
ADD COLUMN IF NOT EXISTS detector_threshold FLOAT NULL DEFAULT NULL;
