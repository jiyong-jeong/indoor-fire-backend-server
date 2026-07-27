-- 이벤트가 시연(데모) 중 발생한 것인지 구분하는 플래그 (FSIF-1482)
ALTER TABLE event
ADD COLUMN IF NOT EXISTS is_demo_mode BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN event.is_demo_mode IS '이벤트 생성 시점의 데모(시연) 모드 여부 — 클라이언트 AND 카메라 데모 모드';
