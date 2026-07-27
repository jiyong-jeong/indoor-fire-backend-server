package com.alchera.indoor_fire.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Client;

/**
 * FSIF-1495: 시운전(commissioning) 운용 중 AI Box 이벤트의 앱 푸시 억제 판정 검증.
 *
 * <ul>
 *   <li>시운전 모드(비데모)면 앱 푸시를 억제한다.</li>
 *   <li>데모(시연) 모드는 시운전보다 우선순위가 높아, 데모 모드면 시운전이어도 억제하지 않는다.</li>
 *   <li>시운전 모드가 아니면 정상 발송한다.</li>
 * </ul>
 */
class CommissioningPushSuppressionTest {

  private Client client(Boolean commissioning) {
    Client c = new Client();
    c.setIsCommissioningMode(commissioning);
    return c;
  }

  @Test
  @DisplayName("시운전 모드 + 비데모 → 앱 푸시 억제")
  void suppressWhenCommissioningAndNotDemo() {
    assertThat(EventCreationService.shouldSuppressPushForCommissioning(client(true), false)).isTrue();
  }

  @Test
  @DisplayName("시운전 모드 + 데모 → 데모 우선순위로 억제하지 않음(정상 발송)")
  void doNotSuppressWhenDemoTakesPriority() {
    assertThat(EventCreationService.shouldSuppressPushForCommissioning(client(true), true)).isFalse();
  }

  @Test
  @DisplayName("정상 운영(시운전 아님) → 억제하지 않음(정상 발송)")
  void doNotSuppressWhenNotCommissioning() {
    assertThat(EventCreationService.shouldSuppressPushForCommissioning(client(false), false)).isFalse();
  }

  @Test
  @DisplayName("시운전 플래그 null 은 억제하지 않음")
  void doNotSuppressWhenCommissioningNull() {
    assertThat(EventCreationService.shouldSuppressPushForCommissioning(client(null), false)).isFalse();
  }
}
