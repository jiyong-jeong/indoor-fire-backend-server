-- client 의 address column 에 unique 제약조건 추가
-- null 인 address empty 로 변경
-- 기존 중복 데이터 처리 (예시: 중복된 address에 접미사 추가)

-- 1. null 값을 'empty'로 변경
UPDATE client
SET address = 'empty'
WHERE address IS NULL;

-- 2. 중복 address 처리
WITH duplicates AS (
  SELECT
    id,
    address,
    ROW_NUMBER() OVER (PARTITION BY address ORDER BY id) AS rn
  FROM client
)
UPDATE client
SET address = client.address || '_' || (duplicates.rn - 1)
FROM duplicates
WHERE client.id = duplicates.id
  AND duplicates.rn > 1;

-- 3. NOT NULL 제약조건 추가
ALTER TABLE client
ALTER COLUMN address SET NOT NULL;

-- 4. UNIQUE 제약조건 추가
ALTER TABLE client
ADD CONSTRAINT unique_address UNIQUE (address);
