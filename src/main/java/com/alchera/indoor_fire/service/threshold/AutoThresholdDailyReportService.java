package com.alchera.indoor_fire.service.threshold;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.AutoThresholdHistory;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.repository.AutoThresholdHistoryRepository;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport;
import com.alchera.indoor_fire.util.time.KstTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 일일 상승 요약 집계/발송 서비스(FSIF-1478 후속).
 *
 * adjusted_at 은 UTC 로 저장되므로, 요약 대상 KST 날짜의 [00:00, 다음날 00:00) 구간을 UTC 로 환산해 조회한다.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutoThresholdDailyReportService {

  private final AutoThresholdHistoryRepository historyRepository;
  private final ClientRepository clientRepository;
  private final AutoThresholdDailyReportNotifier notifier;

  /** 지정 KST 날짜의 상승 요약을 집계한다(목록 상한=maxListed, 발송하지 않음). */
  public AutoThresholdDailyReport buildForDate(LocalDate kstDate, int maxListed) {
    // adjusted_at 은 UTC 저장 → KST [D 00:00, D+1 00:00) 을 UTC 경계로 환산(KstTime, FSIF-1462)
    LocalDateTime fromUtc = KstTime.kstStartOfDayToUtc(kstDate);
    LocalDateTime toUtc = KstTime.kstStartOfDayToUtc(kstDate.plusDays(1));

    List<AutoThresholdHistory> rows = historyRepository.findIncreasesBetween(fromUtc, toUtc);
    return AutoThresholdDailyReport.from(kstDate, rows, resolveClientNames(rows), maxListed);
  }

  /** 지정 KST 날짜 요약을 Slack 으로 발송한다(목록은 상한 100 으로 제한). @return 발송 성공 여부 */
  public boolean sendDailySummary(LocalDate kstDate) {
    log.info("Auto threshold summary: building & sending for {}", kstDate);
    return notifier.notifySummary(buildForDate(kstDate, AutoThresholdDailyReport.MAX_LISTED_CAMERAS));
  }

  /** 발송 없이 텍스트 미리보기만 반환한다(preview 는 상한 없이 전체 목록을 담는다). */
  public String previewText(LocalDate kstDate) {
    return notifier.previewText(buildForDate(kstDate, Integer.MAX_VALUE));
  }

  private Map<UUID, String> resolveClientNames(List<AutoThresholdHistory> rows) {
    Set<UUID> ids = rows.stream()
        .map(AutoThresholdHistory::getClientId)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    Map<UUID, String> names = new HashMap<>();
    for (Client client : clientRepository.findAllById(ids)) {
      String display = (client.getDescription() != null && !client.getDescription().isBlank())
          ? client.getDescription()
          : client.getName();
      names.put(client.getId(), display);
    }
    return names;
  }
}
