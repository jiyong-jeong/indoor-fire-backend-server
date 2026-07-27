package com.alchera.indoor_fire.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Client;

/**
 * ClientRepository 의 파생 쿼리 메서드를 실제 PostgreSQL 컨테이너 + Flyway 스키마 위에서 검증한다.
 * 리포지토리 계층의 매핑/쿼리 정확성을 보장하기 위한 슬라이스 성격의 E2E 테스트.
 */
class ClientRepositoryE2ETest extends BaseE2ETest {

  @Test
  @DisplayName("findByNameAndIsActiveIsTrue — 저장한 활성 클라이언트를 이름으로 조회한다")
  void findByName_returnsSavedClient() {
    Client saved = createClient("repo-name");

    Client found = clientRepository.findByNameAndIsActiveIsTrue(saved.getName());

    assertThat(found).isNotNull();
    assertThat(found.getId()).isEqualTo(saved.getId());
    assertThat(found.getIsActive()).isTrue();
    assertThat(found.getIsDeleted()).isFalse();
  }

  @Test
  @DisplayName("findByName — 존재하지 않는 이름은 null")
  void findByName_unknown_returnsNull() {
    assertThat(clientRepository.findByNameAndIsActiveIsTrue("e2e-no-such-client")).isNull();
  }

  @Test
  @DisplayName("findByAddressAndIsActiveIsTrueAndIsDeletedFalse — 주소로 활성 클라이언트 조회")
  void findByAddress_returnsSavedClient() {
    Client saved = createClient("repo-addr");

    Client found = clientRepository.findByAddressAndIsActiveIsTrueAndIsDeletedFalse(saved.getAddress());

    assertThat(found).isNotNull();
    assertThat(found.getId()).isEqualTo(saved.getId());
  }

  @Test
  @DisplayName("countByIsDeletedFalse — 저장 후 카운트가 증가한다")
  void count_increasesAfterSave() {
    long before = clientRepository.countByIsDeletedFalse();

    createClient("repo-count-1");
    createClient("repo-count-2");

    long after = clientRepository.countByIsDeletedFalse();
    assertThat(after).isEqualTo(before + 2);
  }
}
