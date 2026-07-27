package com.alchera.indoor_fire.util.event;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.experimental.UtilityClass;

@UtilityClass
public class EventValidationUtil {

  /**
   * 카메라 유효성 검증
   */
  public static void validateCamera(Camera camera) throws FireScoutError {
    if (camera == null || !camera.getStatus()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
  }

  /**
   * 클라이언트 접근 권한 검증
   */
  public static void validateClientAccess(Camera camera, java.util.UUID clientId) throws FireScoutError {
    if (!camera.getDevice().getClient().getId().equals(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);
    }
  }
}