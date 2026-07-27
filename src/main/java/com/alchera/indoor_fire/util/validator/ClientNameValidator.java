package com.alchera.indoor_fire.util.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ClientNameValidator implements ConstraintValidator<ValidName, String> {

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    if (value == null || value.isEmpty()) {
      return false;
    }

    // 만약 "ClientName"이 "admin"이라면 유효성 검사 통과
    if (value.equals("admin")) {
      return true;
    }

    // 최소 길이 확인
    if (value.length() < 7) {
      return false;
    }

    // "A"로 시작하는지 확인
    if (!value.startsWith("A")) {
      return false;
    }

    // "A" 이후의 부분이 5자리 우편번호 + 숫자인지 확인
    String postfix = value.substring(1);
    if (!postfix.matches("\\d{5}\\d+")) {
      return false;
    }

    return true;
  }
}
