-- Create user role enum type for hitl_user table (if not exists)
DO $$ BEGIN
    CREATE TYPE hitl_user_role AS ENUM ('ADMIN', 'USER', 'GUEST');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- Create hitl_users table
CREATE TABLE hitl_users (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    name VARCHAR(255),
    description VARCHAR(255),
    email VARCHAR(255),
    phone VARCHAR(255),
    role hitl_user_role NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    login_id VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    salt VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    temp_password VARCHAR(255),
    is_deleted BOOLEAN NOT NULL DEFAULT false,
    deleted_at TIMESTAMP,
    
    -- Constraints
    UNIQUE(login_id)
);

-- Create indexes for better query performance
CREATE INDEX idx_hitl_users_login_id ON hitl_users(login_id);
CREATE INDEX idx_hitl_users_role ON hitl_users(role);
CREATE INDEX idx_hitl_users_is_active ON hitl_users(is_active);
CREATE INDEX idx_hitl_users_is_deleted ON hitl_users(is_deleted);

-- Create trigger to auto-update updated_at column
CREATE OR REPLACE FUNCTION update_hitl_user_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER trigger_hitl_users_updated_at
BEFORE UPDATE ON hitl_users
FOR EACH ROW
EXECUTE FUNCTION update_hitl_user_updated_at();