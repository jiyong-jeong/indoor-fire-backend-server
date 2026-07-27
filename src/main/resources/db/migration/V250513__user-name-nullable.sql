
-- CREATE TABLE users (
--   id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
--   client_id UUID,
--   name VARCHAR(255) NOT NULL,
--   description VARCHAR(255),
--   email VARCHAR(255), 
--   phone VARCHAR(255),
--   role user_role DEFAULT 'GUEST' NOT NULL,
--   created_at TIMESTAMP DEFAULT now(),
--   updated_at TIMESTAMP DEFAULT now(),
--   login_id VARCHAR(255) NOT NULL UNIQUE,
--   password VARCHAR(255) NOT NULL,
--   salt VARCHAR(255) NOT NULL,
--   is_active BOOLEAN NOT NULL DEFAULT TRUE,

--   FOREIGN KEY (client_id) REFERENCES client(id) ON DELETE SET NULL
-- );

-- user name 컬럼에 대한 nullable 설정
ALTER TABLE users 
ALTER COLUMN name DROP NOT NULL;