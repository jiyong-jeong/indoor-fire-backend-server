package com.alchera.indoor_fire.dto.response.internal.client;

import java.util.UUID;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResponseUpdateClientDemoModeDto extends BaseResponse {
    private UUID clientId;
    private String clientName;
    private Boolean isDemoMode;
    
    public ResponseUpdateClientDemoModeDto(UUID clientId, String clientName, Boolean isDemoMode) {
        super();
        this.clientId = clientId;
        this.clientName = clientName;
        this.isDemoMode = isDemoMode;
    }
}