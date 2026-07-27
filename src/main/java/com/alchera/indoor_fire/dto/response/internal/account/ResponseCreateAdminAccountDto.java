package com.alchera.indoor_fire.dto.response.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseCreateAdminDeviceDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * @deprecated Use ResponseCreateAdminDeviceDto instead. This DTO is kept for backward compatibility.
 * Contains both account and device fields for compatibility.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Slf4j
public class ResponseCreateAdminAccountDto extends BaseResponse {
    
    // Account fields (for backward compatibility)
    private UUID accountId;
    private UUID clientId;
    private String name;
    private String description;
    private String createdAt;
    private String updatedAt;
    private Boolean isActive;
    
    // Device fields (mapped from account fields)
    private UUID device;
    private UUID account;

    public ResponseCreateAdminAccountDto(Device device) {
        super();
        log.info("device: {}", device);
        log.info("client: {}", device.getClient());
        
        // Set account fields (backward compatibility)
        this.accountId = device.getId();
        this.clientId = device.getClient().getId();
        this.name = device.getName();
        this.description = device.getDescription();
        this.createdAt = device.getCreatedAt().toString();
        this.updatedAt = device.getUpdatedAt().toString();
        this.isActive = device.getIsActive();
        
        // Set device/account mapping fields
        this.device = device.getId();
        this.account = device.getId(); // account maps to device
    }

    /**
     * Create ResponseCreateAdminAccountDto from ResponseCreateAdminDeviceDto
     * @param deviceResponse Device response DTO
     * @return ResponseCreateAdminAccountDto
     */
    public static ResponseCreateAdminAccountDto fromDeviceResponse(ResponseCreateAdminDeviceDto deviceResponse) {
        ResponseCreateAdminAccountDto accountResponse = new ResponseCreateAdminAccountDto();
        
        // Copy base response fields
        accountResponse.setVersion(deviceResponse.getVersion());
        accountResponse.setCode(deviceResponse.getCode());
        
        // Map device fields to account fields
        accountResponse.setAccountId(deviceResponse.getId());
        accountResponse.setClientId(deviceResponse.getClientId());
        accountResponse.setName(deviceResponse.getName());
        accountResponse.setDescription(deviceResponse.getDescription());
        accountResponse.setCreatedAt(deviceResponse.getCreatedAt());
        accountResponse.setUpdatedAt(deviceResponse.getUpdatedAt());
        accountResponse.setIsActive(deviceResponse.getIsActive());
        
        // Set device/account mapping fields
        accountResponse.setDevice(deviceResponse.getId());
        accountResponse.setAccount(deviceResponse.getId());
        
        return accountResponse;
    }
}