
-- CREATE TABLE session (
--     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
--     user_id UUID NOT NULL,
--     jwt_token VARCHAR(255) NOT NULL,
--     platform_type platform_type NOT NULL,
--     user_agent VARCHAR(255) NOT NULL,
--     created_at TIMESTAMP DEFAULT now(),
--     expired_at TIMESTAMP NOT NULL,
    
--     FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
--     UNIQUE (user_id, platform_type)
-- );

-- jwt_token 을 VARCHAR(255) 에서 TEXT 로 변경
ALTER TABLE session
    ALTER COLUMN user_agent TYPE TEXT;

-- user_agent 를 VARCHAR(255) 에서 TEXT 로 변경
ALTER TABLE session
    ALTER COLUMN jwt_token TYPE TEXT;