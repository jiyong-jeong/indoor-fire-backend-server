package com.alchera.indoor_fire.dto.response.external.account;

import com.alchera.indoor_fire.database.entity.Device;
import lombok.Getter;
import lombok.Setter;

/**
 * Legacy Account sync response DTO
 * @deprecated Use ResponseGetDeviceSyncDto instead
 */
@Getter
@Setter
@Deprecated
public class ResponseGetAccountSyncDto {
  private Boolean isVlmBypass;
  private Boolean isCapturedImageUpload;
  private Boolean isInferenceBypass;
  private Boolean isAnonymizationBypass;
  private Float fireThreshold;
  private Float smokeThreshold;
  private Float personThreshold;
  private Float plateThreshold;
  
  /**
   * Create from Device entity
   */
  public static ResponseGetAccountSyncDto fromDevice(Device device) {
    ResponseGetAccountSyncDto dto = new ResponseGetAccountSyncDto();
    if (device != null) {
      dto.setIsVlmBypass(device.getIsVlmBypass());
      dto.setIsCapturedImageUpload(device.getIsCapturedImageUpload());
      dto.setIsInferenceBypass(device.getIsInferenceBypass());
      dto.setIsAnonymizationBypass(device.getIsAnonymizationBypass());
      dto.setFireThreshold(device.getFireThreshold() != null ? device.getFireThreshold().floatValue() : null);
      dto.setSmokeThreshold(device.getSmokeThreshold() != null ? device.getSmokeThreshold().floatValue() : null);
      dto.setPersonThreshold(device.getPersonThreshold() != null ? device.getPersonThreshold().floatValue() : null);
      dto.setPlateThreshold(device.getPlateThreshold() != null ? device.getPlateThreshold().floatValue() : null);
    }
    return dto;
  }
}