package com.alchera.indoor_fire.util.password;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
@Slf4j
public class PasswordGenerator {
  /*
   * 임시 비밀번호
   * 영문 대,소문자 + 숫자 + 특수문자 13자리
   * 각 종류별로 최소 1개 이상 포함
   */
  public static String generateTempPassword() {
    String upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    String lower = "abcdefghijklmnopqrstuvwxyz";
    String digits = "0123456789";
    String special = "!@#$%^&*()-_=+[]{};:,.<>?";

    int length = 13;
    SecureRandom random = new SecureRandom();
    List<Character> passwordChars = new ArrayList<>();

    // 각 종류별로 1개씩 무조건 추가
    passwordChars.add(upper.charAt(random.nextInt(upper.length())));
    passwordChars.add(lower.charAt(random.nextInt(lower.length())));
    passwordChars.add(digits.charAt(random.nextInt(digits.length())));
    passwordChars.add(special.charAt(random.nextInt(special.length())));

    // 나머지 자리는 랜덤하게 채우기
    String allChars = upper + lower + digits + special;
    for (int i = 4; i < length; i++) {
      passwordChars.add(allChars.charAt(random.nextInt(allChars.length())));
    }

    // 비밀번호를 랜덤하게 섞기 (각 종류가 앞에 몰리는 것 방지)
    Collections.shuffle(passwordChars, random);

    // StringBuilder로 변환
    StringBuilder password = new StringBuilder();
    for (char c : passwordChars) {
      password.append(c);
    }

    return password.toString();
  }

  public static Boolean checkPasswordIsCorrect(String password) {
    // 비밀번호가 null 이거나 길이가 0 이면 false

    if (password == null || password.length() == 0 || password.isEmpty()) {
      return false;
    }

    // 비밀번호가 14 자리 이상이면 false
    if (password.length() >= 21) {
      return false;
    }

    // 비밀번호가 영문 대문자 또는 소문자, 숫자, 특수문자가 모두 포함되어 있으면 true
    boolean hasText = false;
    boolean hasDigit = false;
    boolean hasSpecial = false;

    for (char c : password.toCharArray()) {
      if (Character.isLetter(c)) {
        hasText = true;
      } else if (Character.isDigit(c)) {
        hasDigit = true;
      } else if ("!@#$%^&*()-_=+[]{};:,.<>?".indexOf(c) >= 0) {
        hasSpecial = true;
      }
    }

    // 모든 조건을 만족하면 true
    return hasText && hasDigit && hasSpecial;
  }
}
