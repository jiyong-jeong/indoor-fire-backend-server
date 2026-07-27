package com.alchera.indoor_fire.util.password;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class PasswordGeneratorTest {

  private static final String SPECIAL = "!@#$%^&*()-_=+[]{};:,.<>?";

  @RepeatedTest(20)
  @DisplayName("임시 비밀번호는 13자리이며 대/소문자·숫자·특수문자를 모두 포함한다")
  void generateTempPassword_satisfiesPolicy() {
    String pw = PasswordGenerator.generateTempPassword();

    assertThat(pw).hasSize(13);
    assertThat(pw).matches(".*[A-Z].*");
    assertThat(pw).matches(".*[a-z].*");
    assertThat(pw).matches(".*[0-9].*");
    assertThat(pw.chars().anyMatch(c -> SPECIAL.indexOf(c) >= 0)).isTrue();
    // 정책상 생성된 비밀번호는 검증을 통과해야 한다
    assertThat(PasswordGenerator.checkPasswordIsCorrect(pw)).isTrue();
  }

  @Test
  @DisplayName("null/빈 문자열은 유효하지 않다")
  void checkPassword_nullOrEmpty_isFalse() {
    assertThat(PasswordGenerator.checkPasswordIsCorrect(null)).isFalse();
    assertThat(PasswordGenerator.checkPasswordIsCorrect("")).isFalse();
  }

  @Test
  @DisplayName("21자리 이상이면 유효하지 않다")
  void checkPassword_tooLong_isFalse() {
    String tooLong = "Abcd1234!Abcd1234!Abc"; // 21자
    assertThat(tooLong.length()).isGreaterThanOrEqualTo(21);
    assertThat(PasswordGenerator.checkPasswordIsCorrect(tooLong)).isFalse();
  }

  @Test
  @DisplayName("특수문자가 없으면 유효하지 않다")
  void checkPassword_missingSpecial_isFalse() {
    assertThat(PasswordGenerator.checkPasswordIsCorrect("Abcd1234")).isFalse();
  }

  @Test
  @DisplayName("숫자가 없으면 유효하지 않다")
  void checkPassword_missingDigit_isFalse() {
    assertThat(PasswordGenerator.checkPasswordIsCorrect("Abcdefg!")).isFalse();
  }

  @Test
  @DisplayName("문자/숫자/특수문자를 모두 갖추면 유효하다")
  void checkPassword_valid_isTrue() {
    assertThat(PasswordGenerator.checkPasswordIsCorrect("Abcd123!")).isTrue();
  }
}
