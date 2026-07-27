package com.alchera.indoor_fire.dto.request.internal.user;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RequestCreateAdminUserDto {
  @Schema(description = "클라이언트 ID", example = "123e4567-e89b-12d3-a456-426614174000")
  @NotNull(message = "클라이언트 ID는 필수 항목입니다.")
  private UUID clientId;

  @Schema(description = "계정 이름", example = "홍길동")
  @NotBlank(message = "계정 이름은 필수 항목입니다.")
  @Size(min = 2, max = 45, message = "2자 이상 45자 이하로 입력해주세요.")
  @Pattern(regexp = "^[가-힣a-zA-Z0-9\\s]*$", message = "국문, 영문, 숫자, 공백만 허용됩니다.")
  private String name;

  @Schema(description = "계정 로그인 ID", example = "loginId")
  @NotBlank(message = "로그인 ID는 필수 항목입니다.")
  @Size(min = 2, max = 20, message = "2자 이상 20자 이하로 입력해주세요.")
  @Pattern(regexp = "^[a-zA-Z0-9]*$", message = "영문 대소문자와 숫자만 가능합니다.")
  private String loginId;

  @Schema(description = "계정 설명", example = "홍길동입니다.")
  private String description;

  @Schema(description = "계정 이메일", example = "user@example.com")
  @NotBlank(message = "이메일은 필수 항목입니다.")
  @Email(message = "유효한 이메일 형식이 아닙니다.")
  private String email;

  @Schema(description = "계정 전화번호", example = "010-1234-5678")
  @NotBlank(message = "전화번호는 필수 항목입니다.")
  @Pattern(regexp = "^\\d{2,3}-\\d{3,4}-\\d{4}$", message = "유효한 전화번호 형식이 아닙니다. (예: 02-123-4567)")
  private String phone;

  @Schema(description = "계정 권한", example = "ADMIN, USER, GUEST")
  @NotNull(message = "권한은 필수 항목입니다.")
  private UserRole role;

  @Schema(description = "계정 활성 여부", example = "true")
  boolean isActive;

  public RequestCreateAdminUserDto() {
  }
}
