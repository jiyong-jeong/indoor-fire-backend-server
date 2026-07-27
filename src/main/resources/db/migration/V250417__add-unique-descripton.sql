-- client 의 description column 에 unique 제약조건 추가
-- 기존 중복 데이터 처리 (예시: 중복된 description에 접미사 추가)
UPDATE client c1
SET description = description || '_' || (SELECT COUNT(*) FROM client c2 WHERE c2.description = c1.description AND c2.id < c1.id)
WHERE description IN (
  SELECT description 
  FROM client 
  GROUP BY description 
  HAVING COUNT(*) > 1
);

-- 유니크 인덱스 생성
ALTER TABLE client ADD CONSTRAINT unique_description UNIQUE (description);
