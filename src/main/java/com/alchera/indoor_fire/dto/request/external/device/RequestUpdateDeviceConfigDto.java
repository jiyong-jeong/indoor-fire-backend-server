package com.alchera.indoor_fire.dto.request.external.device;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RequestUpdateDeviceConfigDto {

    @NotNull(message = "Camera configurations are required")
    private List<Map<String, String>> cameras;
}