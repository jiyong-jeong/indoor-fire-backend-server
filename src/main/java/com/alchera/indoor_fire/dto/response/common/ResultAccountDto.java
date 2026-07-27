package com.alchera.indoor_fire.dto.response.common;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use ResultDeviceDto instead. This DTO is kept for backward compatibility.
 * accountId field maps to deviceId internally.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ResultAccountDto {
    UUID accountId;
    UUID clientId;
    String name;
    String description;
    Boolean isActive;
    Boolean isVlmBypass;
    Boolean isCapturedImageUpload;
    Boolean isInferenceBypass;
    String createdAt;
    String updatedAt;

    public ResultAccountDto(Device device) {
        this.accountId = device.getId(); // deviceId maps to accountId for backward compatibility
        this.clientId = device.getClient().getId();
        this.name = device.getName();
        this.description = device.getDescription();
        this.createdAt = device.getCreatedAt().toString();
        this.updatedAt = device.getUpdatedAt().toString();
        this.isActive = device.getIsActive();
        this.isVlmBypass = device.getIsVlmBypass();
        this.isCapturedImageUpload = device.getIsCapturedImageUpload();
        this.isInferenceBypass = device.getIsInferenceBypass() != null ? device.getIsInferenceBypass() : false;
    }

    /**
     * Create ResultAccountDto from ResultDeviceDto
     * @param deviceDto Device result DTO
     * @return ResultAccountDto
     */
    public static ResultAccountDto fromDeviceDto(ResultDeviceDto deviceDto) {
        return ResultAccountDto.builder()
                .accountId(deviceDto.getDeviceId()) // deviceId maps to accountId
                .clientId(deviceDto.getClientId())
                .name(deviceDto.getName())
                .description(deviceDto.getDescription())
                .isActive(deviceDto.getIsActive())
                .isVlmBypass(deviceDto.getIsVlmBypass())
                .isCapturedImageUpload(deviceDto.getIsCapturedImageUpload())
                .isInferenceBypass(deviceDto.getIsInferenceBypass())
                .createdAt(deviceDto.getCreatedAt())
                .updatedAt(deviceDto.getUpdatedAt())
                .build();
    }
}