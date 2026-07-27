package com.alchera.indoor_fire.dto.response.external.device;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.config.DemoModeConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Getter
@Setter
@Slf4j
public class ResponseGetDeviceSyncDto {
  private Boolean isVlmBypass;
  private Boolean isCapturedImageUpload;
  private Boolean isInferenceBypass;
  private Boolean isAnonymizationBypass;
  private Float fireThreshold;
  private Float smokeThreshold;
  private Float personThreshold;
  private Float plateThreshold;
  private Integer imageCaptureInterval;
  private List<Map<String, String>> cameras;

  /**
   * Create from Device entity with camera information
   */
  public static ResponseGetDeviceSyncDto fromDevice(Device device, List<Camera> cameraList) {
    ResponseGetDeviceSyncDto dto = new ResponseGetDeviceSyncDto();
    if (device != null) {
      dto.setIsVlmBypass(device.getIsVlmBypass());
      dto.setIsCapturedImageUpload(device.getIsCapturedImageUpload());
      dto.setIsInferenceBypass(device.getIsInferenceBypass());
      dto.setIsAnonymizationBypass(device.getIsAnonymizationBypass());
      dto.setFireThreshold(device.getFireThreshold() != null ? device.getFireThreshold().floatValue() : null);
      dto.setSmokeThreshold(device.getSmokeThreshold() != null ? device.getSmokeThreshold().floatValue() : null);
      dto.setPersonThreshold(device.getPersonThreshold() != null ? device.getPersonThreshold().floatValue() : null);
      dto.setPlateThreshold(device.getPlateThreshold() != null ? device.getPlateThreshold().floatValue() : null);
      dto.setImageCaptureInterval(device.getImageCaptureInterval());

      // 카메라 설정 정보 추가
      List<Map<String, String>> cameraConfigList = new ArrayList<>();
      if (cameraList != null) {
        for (Camera camera : cameraList) {
          // 감지 토글이 off 인 카메라는 AI Box 동기화 대상에서 제외한다(서버측 필터링).
          // 제외된 카메라는 AI Box 가 스트림/추론을 받지 않으므로 이벤트·추론 이력이 쌓이지 않는다. (FSIF-1469)
          if (camera.getIsInference() != null && !camera.getIsInference()) {
            continue;
          }
          Map<String, String> config = new HashMap<>();
          String streamingRtspUrl = camera.getStreamingInfo() != null ? camera.getStreamingInfo().getUrl() : null;
          String networkRtspUrl = camera.getNetworkInfo() != null ? camera.getNetworkInfo().getUrl() : null;
          String rtspUrl = streamingRtspUrl != null ? streamingRtspUrl : networkRtspUrl;

          config.put("uuid", camera.getId().toString());
          config.put("rtsp_url", rtspUrl);
          config.put("type", camera.getType() != null ? camera.getType().toString() : "NORMAL");
          // 여기까지 온 카메라는 감지 활성 상태(off 는 위에서 제외됨). 계약 유지를 위해 명시적으로 내려보낸다. (FSIF-1469)
          config.put("is_inference", "true");
          cameraConfigList.add(config);
        }
      }
      dto.setCameras(cameraConfigList);
    }
    return dto;
  }

  /**
   * Create from Device entity (backward compatibility)
   */
  public static ResponseGetDeviceSyncDto fromDevice(Device device) {
    return fromDevice(device, null);
  }

  /**
   * Create demo mode configuration with demo cameras only
   */
  public static ResponseGetDeviceSyncDto fromDeviceForDemo(Device device, List<Camera> demoCameraList, DemoModeConfig demoModeConfig) {
    ResponseGetDeviceSyncDto dto = new ResponseGetDeviceSyncDto();
    if (device != null) {
      // Demo mode specific settings
      dto.setIsVlmBypass(demoModeConfig.isVlmBypass());
      dto.setIsInferenceBypass(demoModeConfig.isInferenceBypass());
      dto.setIsAnonymizationBypass(demoModeConfig.isAnonymizationBypass());
      dto.setIsCapturedImageUpload(demoModeConfig.isCapturedImageUpload());
      dto.setImageCaptureInterval(demoModeConfig.getImageCaptureInterval());
      // dto.setIsVlmBypass(device.getIsVlmBypass() != null ? device.getIsVlmBypass()
      // : true);
      // dto.setIsInferenceBypass(device.getIsInferenceBypass() != null ?
      // device.getIsInferenceBypass() : true);
      // dto.setIsAnonymizationBypass(
      // device.getIsAnonymizationBypass() != null ? device.getIsAnonymizationBypass()
      // : true);
      // dto.setIsCapturedImageUpload(
      // device.getIsCapturedImageUpload() != null ? device.getIsCapturedImageUpload()
      // : true);
      // dto.setImageCaptureInterval(device.getImageCaptureInterval() != null ?
      // device.getImageCaptureInterval() : 1);

      // Keep thresholds from device
      dto.setFireThreshold(device.getFireThreshold() != null ? device.getFireThreshold().floatValue() : null);
      dto.setSmokeThreshold(device.getSmokeThreshold() != null ? device.getSmokeThreshold().floatValue() : null);
      dto.setPersonThreshold(device.getPersonThreshold() != null ? device.getPersonThreshold().floatValue() : null);
      dto.setPlateThreshold(device.getPlateThreshold() != null ? device.getPlateThreshold().floatValue() : null);

      // Add demo cameras configuration
      List<Map<String, String>> cameraConfigList = new ArrayList<>();
      if (demoCameraList != null) {
        for (Camera camera : demoCameraList) {
          if (camera.getIsDemoMode() != null && camera.getIsDemoMode()) {
            // 감지 토글이 off 인 카메라는 동기화 대상에서 제외한다(서버측 필터링). (FSIF-1469)
            if (camera.getIsInference() != null && !camera.getIsInference()) {
              continue;
            }
            Map<String, String> config = new HashMap<>();
            String streamingRtspUrl = camera.getStreamingInfo() != null ? camera.getStreamingInfo().getUrl() : null;
            String networkRtspUrl = camera.getNetworkInfo() != null ? camera.getNetworkInfo().getUrl() : null;
            String rtspUrl = streamingRtspUrl != null ? streamingRtspUrl : networkRtspUrl;

            config.put("uuid", camera.getId().toString());
            config.put("rtsp_url", rtspUrl);
            config.put("type", camera.getType() != null ? camera.getType().toString() : "NORMAL");
            // 여기까지 온 카메라는 감지 활성 상태(off 는 위에서 제외됨). 계약 유지를 위해 명시적으로 내려보낸다. (FSIF-1469)
            config.put("is_inference", "true");
            cameraConfigList.add(config);
          }
        }
      }
      dto.setCameras(cameraConfigList);
    }
    return dto;
  }
}