package com.alchera.indoor_fire.dto.request.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.dto.request.internal.device.RequestUpdateAdminDeviceDto;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use RequestUpdateAdminDeviceDto instead. This DTO is kept for backward compatibility.
 * accountId field maps to deviceId internally.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestUpdateAdminAccountDto {
    
    @Schema(description = "Account ID (Device ID로 매핑됨)", example = "123e4567-e89b-12d3-a456-426614174000")
    @NotNull
    private UUID accountId;

    @Schema(description = "Account 이름 (Device 이름으로 매핑됨)", example = "Account1")
    private String name;

    @Schema(description = "Account 설명 (Device 설명으로 매핑됨)", example = "Account1 설명")
    private String description;

    @Schema(description = "Account 활성화 여부 (Device 활성화 여부로 매핑됨)", example = "true")
    private Boolean isActive;

    @Schema(description = "VLM bypass 여부 (Device VLM bypass 여부로 매핑됨)", example = "false")
    private Boolean isVlmBypass;

    @Schema(description = "캡처된 이미지 업로드 여부 (Device 캡처된 이미지 업로드 여부로 매핑됨)", example = "false")
    private Boolean isCapturedImageUpload;

    @Schema(description = "추론 bypass 여부 (Device 추론 bypass 여부로 매핑됨)", example = "false")
    private Boolean isInferenceBypass;

    @Schema(description = "비식별화 우회 여부 (Device 비식별화 우회 여부로 매핑됨)", example = "false")
    private Boolean isAnonymizationBypass;

    @Schema(description = "화재 감지 임계값 (Device 화재 감지 임계값으로 매핑됨)", example = "0.5")
    private Float fireThreshold;

    @Schema(description = "연기 감지 임계값 (Device 연기 감지 임계값으로 매핑됨)", example = "0.5")
    private Float smokeThreshold;

    @Schema(description = "사람 감지 임계값 (Device 사람 감지 임계값으로 매핑됨)", example = "0.5")
    private Float personThreshold;

    @Schema(description = "플레이트 감지 임계값 (Device 플레이트 감지 임계값으로 매핑됨)", example = "0.5")
    private Float plateThreshold;

    /**
     * Convert this account DTO to device DTO
     * @return RequestUpdateAdminDeviceDto
     */
    public RequestUpdateAdminDeviceDto toDeviceDto() {
        return new RequestUpdateAdminDeviceDto(
            this.accountId, // accountId maps to device id
            this.name,
            this.description,
            null, // createdAt
            null, // updatedAt  
            this.isActive,
            this.isVlmBypass,
            this.isCapturedImageUpload,
            this.isInferenceBypass,
            this.isAnonymizationBypass,
            this.fireThreshold,
            this.smokeThreshold,
            this.personThreshold,
            this.plateThreshold,
            null, // imageCaptureInterval
            null, // accessIp
            null, // accessName
            null, // accessPassword
            null, // deviceWorkingDirectoryPath
            null, // aiBoxVersion
            null, // aiBoxUpdatedAt
            null, // aiBoxCreatedAt
            null, // detectionApiServiceVersion
            null, // detectionApiServiceUpdatedAt
            null  // detectionApiServiceCreatedAt
        );
    }
}