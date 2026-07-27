-- Increase access_password column length to accommodate encrypted data
ALTER TABLE device 
ALTER COLUMN access_password TYPE VARCHAR(500);

-- Add comment for the column
COMMENT ON COLUMN device.access_password IS '디바이스 접근 패스워드 (AES 암호화 저장)';