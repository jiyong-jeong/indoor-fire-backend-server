-- Event 테이블에 is_visible 컬럼 추가
-- 이벤트를 고객에게 노출할지 여부를 결정하는 필드
-- 클라이언트의 isFireAlertEnabled가 false일 경우 이 값도 false로 설정

ALTER TABLE event
ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN event.is_visible IS '이벤트 노출 여부 (false: 고객에게 노출하지 않음, true: 정상 노출)';

-- 기존 데이터에 대해 기본값 설정
UPDATE event SET is_visible = TRUE WHERE is_visible IS NULL;

-- 인덱스 추가 (노출 가능한 이벤트만 빠르게 조회하기 위함)
CREATE INDEX IF NOT EXISTS idx_event_is_visible ON event(is_visible) WHERE is_visible = TRUE;