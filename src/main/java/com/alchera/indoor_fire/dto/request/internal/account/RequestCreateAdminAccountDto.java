package com.alchera.indoor_fire.dto.request.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.dto.request.internal.device.RequestCreateAdminDeviceDto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use RequestCreateAdminDeviceDto instead. This DTO is kept for backward compatibility.
 * accountId field maps to deviceId internally.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestCreateAdminAccountDto {

    @Schema(description = "Client ID", example = "123e4567-e89b-12d3-a456-426614174000")
    @NotNull
    private UUID clientId;

    @Schema(description = "Account 이름 (Device 이름으로 매핑됨)", example = "Account1")
    @NotNull
    private String name;

    @NotNull
    @Schema(description = "Account 설명 (Device 설명으로 매핑됨)", example = "Account1 설명")
    private String description;

    /**
     * Convert this account DTO to device DTO
     * @return RequestCreateAdminDeviceDto
     */
    public RequestCreateAdminDeviceDto toDeviceDto() {
        RequestCreateAdminDeviceDto deviceDto = new RequestCreateAdminDeviceDto();
        deviceDto.setClientId(this.clientId);
        deviceDto.setName(this.name);
        deviceDto.setDescription(this.description);
        return deviceDto;
    }
}