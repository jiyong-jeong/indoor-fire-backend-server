package com.alchera.indoor_fire.dto.request.internal.camera;

import java.util.List;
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
public class RequestUpdateCameraDemoModeDto {

    @NotNull(message = "cameraIds is required")
    private List<UUID> cameraIds;

    @NotNull(message = "isDemoMode is required")
    private Boolean isDemoMode;
}