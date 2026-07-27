package com.alchera.indoor_fire.util.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * AES/ECB 암복호화 유틸 단위 테스트. Spring 컨텍스트 없이 @Value 필드를 직접 주입한다.
 */
class PasswordCryptoUtilTest {

  private static final String KEY = "aHVudGVyMjAyNEZpcmVTY291dEtleTE2Qnl0ZXNTZWNyZXQ=";

  private PasswordCryptoUtil util;

  @BeforeEach
  void setUp() {
    util = new PasswordCryptoUtil();
    ReflectionTestUtils.setField(util, "secretKeyBase64", KEY);
  }

  @Test
  @DisplayName("암호화 후 복호화하면 원문이 복원된다")
  void encryptThenDecrypt_roundTrips() {
    String plain = "S3cret-Passw0rd!";
    String encrypted = util.encrypt(plain);

    assertThat(encrypted).isNotNull().isNotEqualTo(plain);
    assertThat(util.decrypt(encrypted)).isEqualTo(plain);
  }

  @Test
  @DisplayName("같은 평문은 결정적으로 같은 암호문을 만든다 (ECB)")
  void encrypt_isDeterministic() {
    assertThat(util.encrypt("hello")).isEqualTo(util.encrypt("hello"));
  }

  @Test
  @DisplayName("null/빈 문자열은 그대로 반환한다")
  void nullOrEmpty_passThrough() {
    assertThat(util.encrypt(null)).isNull();
    assertThat(util.encrypt("")).isEmpty();
    assertThat(util.decrypt(null)).isNull();
    assertThat(util.decrypt("")).isEmpty();
  }

  @Test
  @DisplayName("복호화 불가능한 값은 입력을 그대로 반환한다 (평문 호환)")
  void decrypt_invalidInput_returnsAsIs() {
    String notEncrypted = "plain-text-not-base64-cipher";
    assertThat(util.decrypt(notEncrypted)).isEqualTo(notEncrypted);
  }

  @Test
  @DisplayName("generateBase64Key 는 디코딩 가능한 16바이트 AES 키를 생성한다")
  void generateBase64Key_produces16ByteKey() {
    String generated = PasswordCryptoUtil.generateBase64Key();
    byte[] decoded = java.util.Base64.getDecoder().decode(generated);
    assertThat(decoded).hasSize(16);
  }
}
