package com.alchera.indoor_fire.service.camera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;

/**
 * FSIF-1469: 운영 규모(노드당 카메라 >50)에서 실제로 타는 배치 경로가 stale 오분류를 방어하는지 검증.
 * oldData(status=false) 갱신 SQL 에 is_inference 가드가 들어가야 감지 토글 off 카메라가 장애로 오분류되지 않는다.
 */
@ExtendWith(MockitoExtension.class)
class CameraBatchUpdateServiceInferenceGuardTest {

  @Mock private JdbcTemplate jdbcTemplate;

  @InjectMocks private CameraBatchUpdateService service;

  @Test
  @DisplayName("배치 oldData SQL 은 is_inference=true 로 게이트하여 off 카메라를 status=false 로 강등하지 않는다")
  @SuppressWarnings("unchecked")
  void batchOldDataSql_isGuardedByIsInference() {
    // inactiveThresholdMinutes 는 @Value 미주입 시 0 → thresholdTime≈now, 과거 시각은 oldData 로 분류됨
    Map<UUID, LocalDateTime> processedTimes = new HashMap<>();
    processedTimes.put(UUID.randomUUID(), LocalDateTime.now().minusDays(2));

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
    when(jdbcTemplate.execute(sqlCaptor.capture(), any(PreparedStatementCallback.class)))
        .thenReturn(1);

    service.batchUpdateCameraLastProcessedAt(processedTimes);

    String oldDataSql = sqlCaptor.getValue();
    assertThat(oldDataSql).contains("status = false");
    assertThat(oldDataSql).contains("is_inference = true");
  }
}
