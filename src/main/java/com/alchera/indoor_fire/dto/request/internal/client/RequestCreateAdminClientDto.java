package com.alchera.indoor_fire.dto.request.internal.client;

import com.alchera.indoor_fire.database.types.CustomerType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestCreateAdminClientDto {
  // @Schema(description = "Client 이름(단지 로그인 아이디)", example = "Client1")
  // @NotBlank
  // // @ValidName
  // private String name;

  // 우편번호
  @Schema(description = "Client 우편번호", example = "12345")
  @NotBlank
  @Size(min = 5, max = 5, message = "5자 이내로 입력해주세요.")
  private String zipCode;

  @Schema(description = "Client 설명(단지의 이름)", example = "Client1 설명")
  // 40자 이내
  @NotBlank
  @Size(min = 2, max = 40, message = "40자 이내로 입력해주세요.")
  private String description;

  @Schema(description = "Client 주소", example = "서울시 강남구")
  @NotBlank
  private String address;

  @Schema(description = "Client 이벤트 이미지 사용 여부", example = "true")
  private Boolean eventImage = true;

  @Schema(description = "시운전 모드 사용 여부", example = "false")
  private Boolean isCommissioningMode = false;

  @Schema(description = "시연 모드 사용 여부", example = "false")
  private Boolean isDemoMode = false;

  @Schema(description = "화재 알림 활성화 여부", example = "true")
  private Boolean isFireAlertEnabled = true;

  @Schema(description = "고객 유형", example = "GENERAL")
  private CustomerType customerType = CustomerType.GENERAL;
}
