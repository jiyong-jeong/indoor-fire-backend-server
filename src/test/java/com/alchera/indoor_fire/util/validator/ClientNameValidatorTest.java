package com.alchera.indoor_fire.util.validator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClientNameValidatorTest {

  private ClientNameValidator validator;

  @BeforeEach
  void setUp() {
    validator = new ClientNameValidator();
  }

  @Test
  @DisplayName("null/빈 값은 무효")
  void nullOrEmpty_invalid() {
    assertThat(validator.isValid(null, null)).isFalse();
    assertThat(validator.isValid("", null)).isFalse();
  }

  @Test
  @DisplayName("admin 은 예외적으로 항상 유효")
  void admin_isValid() {
    assertThat(validator.isValid("admin", null)).isTrue();
  }

  @Test
  @DisplayName("A + 5자리 우편번호 + 추가 숫자 패턴은 유효")
  void validPattern_isValid() {
    assertThat(validator.isValid("A063080", null)).isTrue();
    assertThat(validator.isValid("A1234567", null)).isTrue();
  }

  @Test
  @DisplayName("7자 미만은 무효")
  void tooShort_invalid() {
    assertThat(validator.isValid("A06308", null)).isFalse();
  }

  @Test
  @DisplayName("A로 시작하지 않으면 무효")
  void notStartingWithA_invalid() {
    assertThat(validator.isValid("B063080", null)).isFalse();
  }

  @Test
  @DisplayName("A 뒤가 숫자 형식이 아니면 무효")
  void nonNumericPostfix_invalid() {
    assertThat(validator.isValid("Aabcdef0", null)).isFalse();
  }
}
