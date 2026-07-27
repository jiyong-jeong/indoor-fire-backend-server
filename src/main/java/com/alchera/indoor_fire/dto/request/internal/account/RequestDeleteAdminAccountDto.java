package com.alchera.indoor_fire.dto.request.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.dto.request.internal.device.RequestDeleteAdminDeviceDto;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use RequestDeleteAdminDeviceDto instead. This DTO is kept for backward compatibility.
 * accountId field maps to deviceId internally.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestDeleteAdminAccountDto {
    
    @Schema(description = "Account ID (Device ID로 매핑됨)", example = "123e4567-e89b-12d3-a456-426614174000")
    @NotNull
    private UUID accountId;

    /**
     * Convert this account DTO to device DTO
     * @return RequestDeleteAdminDeviceDto
     */
    public RequestDeleteAdminDeviceDto toDeviceDto() {
        RequestDeleteAdminDeviceDto deviceDto = new RequestDeleteAdminDeviceDto();
        deviceDto.setId(this.accountId); // accountId maps to device id
        return deviceDto;
    }
}