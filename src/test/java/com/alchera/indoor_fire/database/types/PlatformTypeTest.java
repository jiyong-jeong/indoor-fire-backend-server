package com.alchera.indoor_fire.database.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.dto.error.FireScoutError;

class PlatformTypeTest {

  @Test
  @DisplayName("getValue 는 enum 이름을 반환한다")
  void getValue_returnsName() {
    assertThat(PlatformType.WEB.getValue()).isEqualTo("WEB");
    assertThat(PlatformType.APP.getValue()).isEqualTo("APP");
  }

  @Test
  @DisplayName("fromValue 는 대소문자를 구분하지 않는다")
  void fromValue_caseInsensitive() throws FireScoutError {
    assertThat(PlatformType.fromValue("web")).isEqualTo(PlatformType.WEB);
    assertThat(PlatformType.fromValue("APP")).isEqualTo(PlatformType.APP);
  }

  @Test
  @DisplayName("알 수 없는 값은 FireScoutError 를 던진다")
  void fromValue_unknown_throws() {
    assertThatThrownBy(() -> PlatformType.fromValue("desktop"))
        .isInstanceOf(FireScoutError.class);
  }
}
