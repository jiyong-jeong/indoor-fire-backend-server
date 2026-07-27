-- HITL 테이블에 updated_at 컬럼 추가 (이미 존재하는지 확인)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 
        FROM information_schema.columns 
        WHERE table_name = 'hitl' 
        AND column_name = 'updated_at'
    ) THEN
        -- 컬럼이 없으면 추가
        ALTER TABLE hitl ADD COLUMN updated_at TIMESTAMP;
        
        -- 기존 데이터에 대해 updated_at 값을 created_at과 동일하게 설정
        UPDATE hitl
        SET updated_at = COALESCE(processed_at, created_at)
        WHERE updated_at IS NULL;
        
        -- updated_at 컬럼을 NOT NULL로 변경
        ALTER TABLE hitl ALTER COLUMN updated_at SET NOT NULL;
    END IF;
END $$;

-- updated_at 컬럼에 대한 설명 추가
COMMENT ON COLUMN hitl.updated_at IS 'HITL 데이터 최종 수정 시간';

-- 기존 트리거가 있으면 먼저 삭제
DROP TRIGGER IF EXISTS trigger_update_hitl_updated_at ON hitl;

-- 기존 함수가 있으면 CASCADE로 삭제 (의존하는 객체도 함께 삭제)
DROP FUNCTION IF EXISTS update_hitl_updated_at() CASCADE;

-- updated_at 자동 업데이트를 위한 트리거 함수 생성
CREATE OR REPLACE FUNCTION update_hitl_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        -- INSERT 시 updated_at이 NULL이면 현재 시간으로 설정
        IF NEW.updated_at IS NULL THEN
            NEW.updated_at = CURRENT_TIMESTAMP;
        END IF;
    ELSIF TG_OP = 'UPDATE' THEN
        -- UPDATE 시 항상 현재 시간으로 갱신
        NEW.updated_at = CURRENT_TIMESTAMP;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 트리거 생성: HITL 테이블이 INSERT 또는 UPDATE될 때 updated_at 자동 처리
CREATE TRIGGER trigger_update_hitl_updated_at
    BEFORE INSERT OR UPDATE ON hitl
    FOR EACH ROW
    EXECUTE FUNCTION update_hitl_updated_at();

-- 인덱스 추가: updated_at 컬럼에 대한 검색 성능 향상
CREATE INDEX IF NOT EXISTS idx_hitl_updated_at ON hitl(updated_at);