-- Session 테이블 추가
-- id : primary key, uuid 
-- userId : user 테이블의 id, uuid
-- jwtToken : token string 데이터
-- platform : App, Web 구분 짓는 enum String 데이터
-- userAgent : header 에 포함된 client 의 userAgent 데이터
-- createdAt : 토큰 생성 날짜
-- expiredAt : 토큰 만료 날짜
-- foreignKey ( userId )
-- uniqueKey ( userId, platform )

CREATE TYPE platform_type AS ENUM ('WEB', 'APP');

CREATE TABLE session (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    jwt_token VARCHAR(255) NOT NULL,
    platform_type platform_type NOT NULL,
    user_agent VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT now(),
    expired_at TIMESTAMP NOT NULL,
    
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE (user_id, platform_type)
);