CREATE TABLE client (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(255) NOT NULL,
  description VARCHAR(255),
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  
  UNIQUE (name)
  
);

CREATE TABLE account (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  client_id UUID,
  name VARCHAR(255) NOT NULL,
  description VARCHAR(255),
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),

  FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE SET NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE (client_id, name)
);

CREATE TYPE user_role AS ENUM ('ADMIN', 'USER', 'GUEST');

CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  client_id UUID,
  name VARCHAR(255) NOT NULL,
  description VARCHAR(255),
  email VARCHAR(255), 
  phone VARCHAR(255),
  role user_role DEFAULT 'GUEST' NOT NULL,
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),
  login_id VARCHAR(255) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  salt VARCHAR(255) NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,

  FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE SET NULL
);

CREATE TABLE camera (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id UUID,
  status BOOLEAN NOT NULL DEFAULT FALSE,
  name VARCHAR(255) NOT NULL,
  description VARCHAR(255),
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),
  position JSONB,
  network JSONB,
  streaming JSONB,
  video JSONB,
  recent_image_path VARCHAR(255),

  FOREIGN KEY (account_id) REFERENCES account(id) ON DELETE CASCADE
);

CREATE TABLE event (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id UUID,
  camera_id UUID,
  event_time TIMESTAMP DEFAULT now(),
  image_path VARCHAR(255),

  FOREIGN KEY (account_id) REFERENCES account(id) ON DELETE CASCADE,
  FOREIGN KEY (camera_id) REFERENCES camera(id) ON DELETE CASCADE
);

CREATE TABLE api_histories (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  client_id UUID,
  account_id UUID,
  end_time TIMESTAMP,
  start_time TIMESTAMP DEFAULT now(),
  api_name VARCHAR(255),
  error_message VARCHAR(255),
  status VARCHAR(255),
  client_ip VARCHAR(255),
  method VARCHAR(255),

  FOREIGN KEY (account_id) REFERENCES account(id) ON DELETE CASCADE
);

CREATE TABLE user_event_check_histories (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID,
  event_id UUID,
  check_time TIMESTAMP DEFAULT now(),

  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE CASCADE,
  UNIQUE (user_id, event_id)
);

ALTER TABLE camera
ADD COLUMN recent_event_id UUID NULL;

ALTER TABLE camera
ADD CONSTRAINT fk_recent_event_id
FOREIGN KEY (recent_event_id)
REFERENCES event(id)
ON DELETE SET NULL;


-- admin client 생성
INSERT INTO client (name, description)
VALUES ('admin', 'Administrator client')
RETURNING id;

-- 위의 쿼리 실행 결과로 얻은 ID를 아래의 client_id에 사용해야 합니다.
-- 여기서는 예시로 UUID를 직접 생성하여 사용합니다.

-- admin 사용자 생성
INSERT INTO users (
    client_id,
    name,
    login_id,
    password,
    salt,
    role,
    is_active
)
VALUES (
    (SELECT id FROM client WHERE name = 'admin'), -- client 테이블에서 'admin' 이름을 가진 레코드의 id를 가져옵니다.
    'admin',
    'admin',
    'YWxjaGVyYS1hZG1pbnNRaXZvZm9MaFdMN3BYc3F5MTB5VEE9PQ==',
    'sQivofoLhWL7pXsqy10yTA==',
    'ADMIN',
    true
);

-- 먼저 기존의 device_type을 삭제합니다 (만약 이미 생성했다면)
DROP TYPE IF EXISTS device_type;

-- 새로운 device_type ENUM을 생성합니다
CREATE TYPE device_type AS ENUM ('WEB', 'ANDROID', 'IOS');

-- user_tokens 테이블을 생성합니다
CREATE TABLE user_firebase_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL,
  token VARCHAR(255) NOT NULL,
  device_type device_type NOT NULL,
  device_info JSONB,
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP DEFAULT now(),
  last_used_at TIMESTAMP,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,

  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE (token)
);

-- 인덱스 생성
CREATE INDEX idx_user_tokens_user_id ON user_firebase_tokens(user_id);
CREATE INDEX idx_user_tokens_token ON user_firebase_tokens(token);
CREATE INDEX idx_user_tokens_device_type ON user_firebase_tokens(device_type);
