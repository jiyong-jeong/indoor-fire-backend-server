package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.List;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResponseUpdateCameraDemoModeDto extends BaseResponse {
    private Integer updatedCount;
    private List<CameraDemoModeResult> cameras;
    
    public ResponseUpdateCameraDemoModeDto(Integer updatedCount, List<CameraDemoModeResult> cameras) {
        super();
        this.updatedCount = updatedCount;
        this.cameras = cameras;
    }
}