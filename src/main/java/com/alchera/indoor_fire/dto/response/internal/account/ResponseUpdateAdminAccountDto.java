package com.alchera.indoor_fire.dto.response.internal.account;

import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseUpdateAdminDeviceDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use ResponseUpdateAdminDeviceDto instead. This DTO is kept for backward compatibility.
 * Contains both account and device fields for compatibility.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ResponseUpdateAdminAccountDto extends BaseResponse {
    
    // Account fields (for backward compatibility)
    private UUID accountId;
    private String name;
    private String description;
    private String createdAt;
    private String updatedAt;
    private Boolean isActive;
    
    // Device fields (mapped from account fields)
    private UUID device;
    private UUID account;

    public ResponseUpdateAdminAccountDto(Device device) {
        super();
        
        // Set account fields (backward compatibility)
        this.accountId = device.getId();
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
     * Create ResponseUpdateAdminAccountDto from ResponseUpdateAdminDeviceDto
     * @param deviceResponse Device response DTO
     * @return ResponseUpdateAdminAccountDto
     */
    public static ResponseUpdateAdminAccountDto fromDeviceResponse(ResponseUpdateAdminDeviceDto deviceResponse) {
        ResponseUpdateAdminAccountDto accountResponse = new ResponseUpdateAdminAccountDto();
        
        // Copy base response fields
        accountResponse.setVersion(deviceResponse.getVersion());
        accountResponse.setCode(deviceResponse.getCode());
        
        // Map device fields to account fields
        accountResponse.setAccountId(deviceResponse.getId());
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