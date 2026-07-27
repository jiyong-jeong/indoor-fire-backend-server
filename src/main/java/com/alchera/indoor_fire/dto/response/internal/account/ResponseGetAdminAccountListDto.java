package com.alchera.indoor_fire.dto.response.internal.account;

import java.util.List;
import java.util.stream.Collectors;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.common.ResultAccountDto;
import com.alchera.indoor_fire.dto.response.common.ResultDeviceDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseGetAdminDeviceListDto;
import com.alchera.indoor_fire.dto.response.internal.device.ResultGetAdminDeviceDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use ResponseGetAdminDeviceListDto instead. This DTO is kept for backward compatibility.
 * Contains both accounts and devices fields for compatibility.
 */
@Deprecated
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ResponseGetAdminAccountListDto extends BaseResponse {
    
    // Account fields (for backward compatibility)
    private List<ResultAccountDto> accounts;
    
    // Device fields (mapped from accounts)
    private List<ResultGetAdminDeviceDto> devices;

    public ResponseGetAdminAccountListDto(List<ResultGetAdminDeviceDto> devices) {
        super();
        this.devices = devices;
        // Convert devices to accounts for backward compatibility
        this.accounts = devices.stream()
                .map(device -> ResultAccountDto.builder()
                    .accountId(device.getId())
                    .name(device.getName())
                    .description(device.getDescription())
                    .createdAt(device.getCreatedAt().toString())
                    .build())
                .collect(Collectors.toList());
    }

    public ResponseGetAdminAccountListDto(List<ResultAccountDto> accounts, boolean fromAccounts) {
        super();
        this.accounts = accounts;
        // For backward compatibility, we don't need to populate devices when constructing from accounts
        this.devices = null; // Will be populated if needed
    }

    /**
     * Create ResponseGetAdminAccountListDto from ResponseGetAdminDeviceListDto
     * @param deviceResponse Device response DTO
     * @return ResponseGetAdminAccountListDto
     */
    public static ResponseGetAdminAccountListDto fromDeviceResponse(ResponseGetAdminDeviceListDto deviceResponse) {
        ResponseGetAdminAccountListDto accountResponse = new ResponseGetAdminAccountListDto();
        
        // Copy base response fields
        accountResponse.setVersion(deviceResponse.getVersion());
        accountResponse.setCode(deviceResponse.getCode());
        
        // Set devices field
        accountResponse.setDevices(deviceResponse.getDevices());
        
        // Convert devices to accounts for backward compatibility
        if (deviceResponse.getDevices() != null) {
            accountResponse.setAccounts(deviceResponse.getDevices().stream()
                    .map(device -> ResultAccountDto.builder()
                        .accountId(device.getId())
                        .name(device.getName())
                        .description(device.getDescription())
                        .createdAt(device.getCreatedAt().toString())
                        .build())
                    .collect(Collectors.toList()));
        }
        
        return accountResponse;
    }
}