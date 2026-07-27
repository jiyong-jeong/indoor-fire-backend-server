package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CameraDemoModeResult {
    private UUID uuid;
    private String cameraName;
    private Boolean status;
    private Boolean isDemoMode;
}