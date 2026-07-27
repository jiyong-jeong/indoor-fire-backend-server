package com.alchera.indoor_fire.dto.response.internal.camera;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CameraValidationResult {
    private int rowNumber;
    private String cameraName;
    private String deviceId;
    private String errorMessage;
    private boolean isValid;
    
    public static CameraValidationResult valid(int rowNumber, String cameraName, String deviceId) {
        return new CameraValidationResult(rowNumber, cameraName, deviceId, null, true);
    }
    
    public static CameraValidationResult invalid(int rowNumber, String cameraName, String deviceId, String errorMessage) {
        return new CameraValidationResult(rowNumber, cameraName, deviceId, errorMessage, false);
    }
}