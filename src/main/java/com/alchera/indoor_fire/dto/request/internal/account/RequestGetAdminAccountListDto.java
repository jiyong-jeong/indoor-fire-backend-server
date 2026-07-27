package com.alchera.indoor_fire.dto.request.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.dto.request.internal.device.RequestGetAdminDeviceListDto;

import com.google.firebase.database.annotations.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use RequestGetAdminDeviceListDto instead. This DTO is kept for backward compatibility.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestGetAdminAccountListDto {
    
    @Schema(description = "클라이언트 ID", example = "123e4567-e89b-12d3-a456-426614174000")
    @NotNull
    private UUID clientId;

    /**
     * Convert this account DTO to device DTO
     * @return RequestGetAdminDeviceListDto
     */
    public RequestGetAdminDeviceListDto toDeviceDto() {
        RequestGetAdminDeviceListDto deviceDto = new RequestGetAdminDeviceListDto();
        deviceDto.setClientId(this.clientId);
        return deviceDto;
    }
}