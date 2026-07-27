package com.alchera.indoor_fire.dto.request.internal.client;

import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RequestUpdateClientDemoModeDto {
    
    @NotNull(message = "clientId is required")
    private UUID clientId;
    
    @NotNull(message = "isDemoMode is required")
    private Boolean isDemoMode;
}