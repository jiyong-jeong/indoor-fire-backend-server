ALTER TABLE device
ADD COLUMN pre_demo_is_vlm_bypass BOOLEAN,
ADD COLUMN pre_demo_is_inference_bypass BOOLEAN,
ADD COLUMN pre_demo_is_anonymization_bypass BOOLEAN,
ADD COLUMN pre_demo_is_captured_image_upload BOOLEAN,
ADD COLUMN pre_demo_image_capture_interval INTEGER;
