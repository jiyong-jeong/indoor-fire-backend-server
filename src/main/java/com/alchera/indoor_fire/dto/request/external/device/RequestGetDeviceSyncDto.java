package com.alchera.indoor_fire.dto.request.external.device;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for device synchronization
 * Used for external device sync API calls
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RequestGetDeviceSyncDto {
    
    @Schema(description = "Client ID")
    private UUID clientId;
    
    @Schema(description = "Device ID")
    private UUID deviceId;
    
    @Schema(description = "Account ID (for backward compatibility - same as deviceId)")
    private UUID accountId;
}