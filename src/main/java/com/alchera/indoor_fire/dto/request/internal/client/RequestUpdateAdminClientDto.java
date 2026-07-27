package com.alchera.indoor_fire.dto.request.internal.client;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.CustomerType;
import com.alchera.indoor_fire.util.validator.ValidName;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestUpdateAdminClientDto {
  @Schema(description = "Client ID", example = "123e4567-e89b-12d3-a456-426614174000")
  private UUID id;

  @Schema(description = "Client 이름", example = "Client1")
  private String name;

  @Schema(description = "Client 설명", example = "Client1 설명")
  private String description;

  @Schema(description = "Client 주소", example = "서울시 강남구")
  private String address;

  @Schema(description = "Client 활성화 여부", example = "true")
  private Boolean isActive;

  @Schema(description = "Client 이벤트 이미지 사용 여부", example = "true")
  private Boolean eventImage;

  @Schema(description = "시운전 모드 사용 여부", example = "false")
  private Boolean isCommissioningMode;

  @Schema(description = "시연 모드 사용 여부", example = "false")
  private Boolean isDemoMode;

  @Schema(description = "화재 알림 활성화 여부", example = "true")
  private Boolean isFireAlertEnabled;

  @Schema(description = "고객 유형", example = "GENERAL")
  private CustomerType customerType;
}
