package com.alchera.indoor_fire.dto.response.internal.camera;

import java.util.List;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ResponseGetDemoModeCamerasDto extends BaseResponse {
    private List<CameraDemoModeResult> cameras;
    private Integer totalCount;
    
    public ResponseGetDemoModeCamerasDto(List<CameraDemoModeResult> cameras) {
        super();
        this.cameras = cameras;
        this.totalCount = cameras != null ? cameras.size() : 0;
    }
}