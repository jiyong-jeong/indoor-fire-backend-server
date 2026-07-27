package com.alchera.indoor_fire.dto.request.internal.account;

import com.alchera.indoor_fire.dto.request.internal.device.RequestCreateAdminDeviceTokenDto;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use RequestCreateAdminDeviceTokenDto instead. This DTO is kept for backward compatibility.
 * accountId field maps to deviceId internally.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestCreateAdminAccountTokenDto {
    
    @NotNull
    @Schema(description = "발행할 계정 (Device ID로 매핑됨)", example = "발행할 계정")
    private String accountId;

    /**
     * Convert this account DTO to device DTO
     * @return RequestCreateAdminDeviceTokenDto
     */
    public RequestCreateAdminDeviceTokenDto toDeviceDto() {
        RequestCreateAdminDeviceTokenDto deviceDto = new RequestCreateAdminDeviceTokenDto();
        deviceDto.setDeviceId(this.accountId); // accountId maps to deviceId
        return deviceDto;
    }
}