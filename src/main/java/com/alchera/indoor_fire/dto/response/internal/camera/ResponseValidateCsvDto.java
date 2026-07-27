package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResponseValidateCsvDto {
    private List<CameraValidationResult> validRows;
    private List<CameraValidationResult> invalidRows;
    private int totalRows;
    private int validCount;
    private int invalidCount;
}