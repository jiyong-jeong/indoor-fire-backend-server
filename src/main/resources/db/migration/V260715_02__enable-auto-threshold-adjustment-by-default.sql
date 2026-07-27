-- 자동 임계값 조정(is_auto_threshold_adjustment)을 기본 활성화로 전환. (FSIF-1478)
-- 신규 카메라 기본값을 true 로 바꾸고, 기존에 false 로 남아 있던 카메라도 모두 켠다.
ALTER TABLE camera
    ALTER COLUMN is_auto_threshold_adjustment SET DEFAULT true;

UPDATE camera
   SET is_auto_threshold_adjustment = true
 WHERE is_auto_threshold_adjustment = false;
