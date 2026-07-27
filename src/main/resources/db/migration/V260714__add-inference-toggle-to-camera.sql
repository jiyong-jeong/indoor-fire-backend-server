-- 카메라별 화재/연기 감지 이벤트 on/off 토글. (FSIF-1469)
-- HTIL 폐지로 오알람이 모두 Front Office 로 노출되는 상황에 대비해, 특정 카메라의
-- 감지 자체를 백오피스에서 끌 수 있도록 한다. fire·smoke 는 분리하지 않고 하나로 통합
-- 운용하며(eventThreshold 단일 임계값과 동일), off 인 카메라는 AI Box 동기화 응답에서
-- 필터링되어 감지가 이벤트/추론 이력으로 이어지지 않는다.
ALTER TABLE camera
    ADD COLUMN is_inference BOOLEAN NOT NULL DEFAULT true;

COMMENT ON COLUMN camera.is_inference IS '카메라별 화재/연기 감지 이벤트 활성화 여부(통합 운용). false 면 AI Box 동기화에서 필터링되어 이벤트/추론 이력이 쌓이지 않음.';
