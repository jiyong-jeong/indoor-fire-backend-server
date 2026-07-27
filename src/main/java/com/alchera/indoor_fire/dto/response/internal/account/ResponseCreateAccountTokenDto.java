package com.alchera.indoor_fire.dto.response.internal.account;

import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import com.alchera.indoor_fire.dto.response.internal.device.ResponseCreateDeviceTokenDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * @deprecated Use ResponseCreateDeviceTokenDto instead. This DTO is kept for backward compatibility.
 */
@Deprecated
@Data
@Builder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ResponseCreateAccountTokenDto extends BaseResponse {
    
    private String token;

    public ResponseCreateAccountTokenDto(String token) {
        super();
        this.token = token;
    }

    /**
     * Create ResponseCreateAccountTokenDto from ResponseCreateDeviceTokenDto
     * @param deviceResponse Device token response DTO
     * @return ResponseCreateAccountTokenDto
     */
    public static ResponseCreateAccountTokenDto fromDeviceResponse(ResponseCreateDeviceTokenDto deviceResponse) {
        ResponseCreateAccountTokenDto accountResponse = new ResponseCreateAccountTokenDto();
        
        // Copy base response fields
        accountResponse.setVersion(deviceResponse.getVersion());
        accountResponse.setCode(deviceResponse.getCode());
        
        // Copy token field
        accountResponse.setToken(deviceResponse.getToken());
        
        return accountResponse;
    }
}