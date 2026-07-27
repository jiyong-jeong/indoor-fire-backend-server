package com.alchera.indoor_fire.dto.request.internal.version;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.ServiceTarget;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateVersionDto {
  
  @Schema(description = "버전 ID", example = "550e8400-e29b-41d4-a716-446655440000")
  @NotNull(message = "버전 ID는 필수입니다")
  private UUID id;
  
  @Schema(description = "버전", example = "1.0.0")
  @Size(max = 100, message = "버전은 100자 이하여야 합니다")
  private String version;
  
  @Schema(description = "서비스 대상", example = "AI_BOX", allowableValues = {"AI_BOX", "DETECTION_API_SERVICE"})
  private ServiceTarget serviceTarget;
  
  @Schema(description = "화재 임계값", example = "0.50", minimum = "0.00", maximum = "9.99")
  @Min(value = 0, message = "화재 임계값은 0.00 이상이어야 합니다")
  @Max(value = 9, message = "화재 임계값은 9.99 이하여야 합니다")
  private Float fireThreshold;
  
  @Schema(description = "연기 임계값", example = "0.50", minimum = "0.00", maximum = "9.99")
  @Min(value = 0, message = "연기 임계값은 0.00 이상이어야 합니다")
  @Max(value = 9, message = "연기 임계값은 9.99 이하여야 합니다")
  private Float smokeThreshold;
  
  @Schema(description = "사람 임계값", example = "0.50", minimum = "0.00", maximum = "9.99")
  @Min(value = 0, message = "사람 임계값은 0.00 이상이어야 합니다")
  @Max(value = 9, message = "사람 임계값은 9.99 이하여야 합니다")
  private Float personThreshold;
  
  @Schema(description = "번호판 임계값", example = "0.50", minimum = "0.00", maximum = "9.99")
  @Min(value = 0, message = "번호판 임계값은 0.00 이상이어야 합니다")
  @Max(value = 9, message = "번호판 임계값은 9.99 이하여야 합니다")
  private Float plateThreshold;
}