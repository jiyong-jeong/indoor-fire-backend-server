-- Session 테이블에 custom_header 컬럼 추가
-- custom_header : JWT 토큰을 발급할 때, header 에 포함된 custom header 데이터

ALTER TABLE session
ADD COLUMN custom_header VARCHAR(255) DEFAULT NULL;

-- Session 테이블의 user_agent 컬럼을 nullable 하도록 변경
ALTER TABLE session
ALTER COLUMN user_agent DROP NOT NULL;