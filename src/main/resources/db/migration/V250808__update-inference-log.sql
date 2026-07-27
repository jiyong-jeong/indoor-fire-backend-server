-- inference_log 테이블의 컬럼명 변경 (존재하는 경우에만)
-- vlm_description -> description_vlm
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'inference_log' 
        AND column_name = 'vlm_description'
    ) THEN
        ALTER TABLE inference_log RENAME COLUMN vlm_description TO description_vlm;
    END IF;
END $$;

-- fire_detections -> fire_detections_ai_box
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'inference_log' 
        AND column_name = 'fire_detections'
    ) THEN
        ALTER TABLE inference_log RENAME COLUMN fire_detections TO fire_detections_ai_box;
    END IF;
END $$;

-- smoke_detections -> smoke_detections_ai_box
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'inference_log' 
        AND column_name = 'smoke_detections'
    ) THEN
        ALTER TABLE inference_log RENAME COLUMN smoke_detections TO smoke_detections_ai_box;
    END IF;
END $$;

-- person_detections -> person_detections_ai_box
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'inference_log' 
        AND column_name = 'person_detections'
    ) THEN
        ALTER TABLE inference_log RENAME COLUMN person_detections TO person_detections_ai_box;
    END IF;
END $$;

-- plate_detections -> plate_detections_ai_box
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'inference_log' 
        AND column_name = 'plate_detections'
    ) THEN
        ALTER TABLE inference_log RENAME COLUMN plate_detections TO plate_detections_ai_box;
    END IF;
END $$;

-- 새 컬럼들 추가 (존재하지 않는 경우에만)
ALTER TABLE inference_log
ADD COLUMN IF NOT EXISTS fire_detected BOOLEAN DEFAULT FALSE,
ADD COLUMN IF NOT EXISTS process_time_vlm DOUBLE PRECISION DEFAULT 0.0,
ADD COLUMN IF NOT EXISTS event_request_end_timestamp BIGINT;