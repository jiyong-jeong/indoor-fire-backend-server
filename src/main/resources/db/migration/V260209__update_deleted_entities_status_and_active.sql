-- 마이그레이션: 소프트 삭제된 엔티티들의 status와 isActive 필드 업데이트
-- 설명: isDeleted=true인 모든 엔티티에 대해 status=false 및/또는 isActive=false로 설정
-- 관련된 하위 엔티티들도 함께 캐스케이드 업데이트 처리
-- 날짜: 2026-02-09

-- 삭제된 클라이언트: isActive를 false로 설정
UPDATE client 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 삭제된 디바이스: isActive를 false로 설정
UPDATE device 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 삭제된 카메라: status와 isActive 모두 false로 설정
UPDATE camera 
SET status = false, 
    is_active = false 
WHERE is_deleted = true AND (status = true OR is_active = true);

-- 삭제된 사용자: isActive를 false로 설정
UPDATE users 
SET is_active = false 
WHERE is_deleted = true AND is_active = true;

-- 관련 엔티티 캐스케이드 업데이트
-- 클라이언트가 삭제되면 관련된 디바이스, 카메라, 사용자도 업데이트

-- 삭제된 클라이언트에 속한 디바이스 업데이트
UPDATE device d
SET is_active = false
FROM client c
WHERE d.client_id = c.id 
  AND c.is_deleted = true 
  AND d.is_active = true;

-- 삭제된 클라이언트의 디바이스에 속한 카메라 업데이트
UPDATE camera cam
SET status = false, 
    is_active = false
FROM device d
INNER JOIN client c ON d.client_id = c.id
WHERE cam.device_id = d.id 
  AND c.is_deleted = true 
  AND (cam.status = true OR cam.is_active = true);

-- 삭제된 클라이언트에 속한 사용자 업데이트
UPDATE users u
SET is_active = false
FROM client c
WHERE u.client_id = c.id 
  AND c.is_deleted = true 
  AND u.is_active = true;

-- 디바이스가 삭제되면 해당 카메라들도 업데이트
UPDATE camera cam
SET status = false, 
    is_active = false
FROM device d
WHERE cam.device_id = d.id 
  AND d.is_deleted = true 
  AND (cam.status = true OR cam.is_active = true);

-- 업데이트 결과 로깅
DO $$
DECLARE
    updated_clients INTEGER;
    updated_devices INTEGER;
    updated_cameras INTEGER;
    updated_users INTEGER;
BEGIN
    -- 업데이트된 레코드 수 카운트
    SELECT COUNT(*) INTO updated_clients FROM client WHERE is_deleted = true AND is_active = false;
    SELECT COUNT(*) INTO updated_devices FROM device WHERE is_deleted = true AND is_active = false;
    SELECT COUNT(*) INTO updated_cameras FROM camera WHERE is_deleted = true AND status = false AND is_active = false;
    SELECT COUNT(*) INTO updated_users FROM users WHERE is_deleted = true AND is_active = false;
    
    -- 결과 로깅
    RAISE NOTICE '마이그레이션 완료:';
    RAISE NOTICE '  - 삭제된 클라이언트 % 건 업데이트', updated_clients;
    RAISE NOTICE '  - 삭제된 디바이스 % 건 업데이트', updated_devices;
    RAISE NOTICE '  - 삭제된 카메라 % 건 업데이트', updated_cameras;
    RAISE NOTICE '  - 삭제된 사용자 % 건 업데이트', updated_users;
END $$;