package com.alchera.indoor_fire.service.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.alchera.indoor_fire.service.report.WeeklyReportDispatchOutcome.Category;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 주간 리포트 전체 발송 이후, 발송 결과 요약을 전용 Slack webhook 으로 1회 발송한다(FSIF-1437).
 *
 * - 채널: 이슈에 지정된 전용 incoming webhook (slack.webhook.weekly-report.url)
 * - 메시지 타이틀에 모드(PROD/QA/DEV/LOCAL)를 표시 (service.api.service.url 문자열로 추론)
 * - 실패가 0건이어도 항상 요약을 발송한다.
 *
 * 메시지 포맷(FSIF-1437 후속 — 담당자 답변 4-a,b): 가독성을 위해 Slack Block Kit(헤더·구분선·굵은 섹션)으로
 * 구성하되, 사유는 한글로 정돈한 리스트로 표기한다. Block Kit 미지원 클라이언트를 위해 동일 내용을
 * 순수 텍스트({@link #buildMessage})로 top-level "text" 필드에 fallback 으로 함께 싣는다.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportSummaryNotifier {

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  @Value("${slack.webhook.weekly-report.url:}")
  private String webhookUrl;

  @Value("${service.api.service.url:}")
  private String serviceApiUrl;

  public void notifyResult(WeeklyReportDispatchSummary summary) {
    if (webhookUrl == null || webhookUrl.isBlank()) {
      log.warn("Weekly report summary webhook URL is not configured. Skipping summary notification.");
      return;
    }
    String environment = resolveEnvironment(serviceApiUrl);
    send(buildMessage(summary, environment), buildBlocks(summary, environment));
  }

  /** 순수 함수 — 발송 결과 집계를 Slack 메시지 텍스트로 변환한다(테스트 용이성). */
  static String buildMessage(WeeklyReportDispatchSummary summary, String environment) {
    List<WeeklyReportDispatchOutcome> dataIncomplete = summary.byCategory(Category.SENT_DATA_INCOMPLETE);
    List<WeeklyReportDispatchOutcome> sendFailures = summary.byCategory(Category.SEND_FAILURE);
    List<WeeklyReportDispatchOutcome> notSent = summary.byCategory(Category.NOT_SENT);
    List<WeeklyReportDispatchOutcome> skippedNoData = summary.byCategory(Category.SKIPPED_NO_DATA);
    List<WeeklyReportDispatchOutcome> skippedUnassigned = summary.byCategory(Category.SKIPPED_UNASSIGNED);

    // 이메일이 나간 건 모두 발송 성공으로 집계한다(SUCCESS + 부분 데이터 미수집). 부분 데이터 미수집은 그 하위에 별도 안내(FSIF-1450).
    int sentCount = summary.countByCategory(Category.SUCCESS) + dataIncomplete.size();
    // 미발송 = 수신자 없음 + 데이터 미수집 + 판정 제외 + 발송 실패(2026-07-14 피드백 재분류).
    int notSentCount = notSent.size() + skippedNoData.size() + skippedUnassigned.size() + sendFailures.size();

    StringBuilder sb = new StringBuilder();
    sb.append("📊 *[주간 리포트 발송 결과] [").append(environment).append("]*\n");
    sb.append("🗓️ 기간: ").append(summary.getStartDate()).append(" ~ ").append(summary.getEndDate()).append("\n\n");

    sb.append("• 발송 성공: ").append(sentCount).append("\n");
    sb.append("   └ 그 중 부분 데이터 미수집(device 지표만 비어있는 고객사): ").append(dataIncomplete.size()).append("\n");
    sb.append("• 미발송: ").append(notSentCount).append("\n");
    sb.append("   └ 그 중 수신자 없음(수신자 0명): ").append(notSent.size()).append("\n");
    sb.append("   └ 그 중 데이터 미수집(job이 있으나 데이터 없음): ").append(skippedNoData.size()).append("\n");
    sb.append("   └ 그 중 판정 제외(prometheusJob 미설정): ").append(skippedUnassigned.size()).append("\n");
    sb.append("   └ 기타 오류로 인한 발송 실패(SMTP 실패): ").append(sendFailures.size()).append("\n");

    // 디버깅용 사유별 명단(담당자 답변 4). 판정 제외 device 단위 ℹ️ 섹션은 고객사 단위 미발송 카운트로 대체되어 제거됨.
    appendListSection(sb, "🟡 발송됨 · 부분 데이터 미수집 고객사", dataIncomplete, "데이터 미수집 디바이스");
    appendListSection(sb, "🚫 데이터 미수집으로 미발송한 고객사", skippedNoData, "미수집 디바이스");
    appendListSection(sb, "🟣 판정 제외로 미발송한 고객사", skippedUnassigned, "판정 제외 디바이스");
    appendReasonSection(sb, "🟠 발송 실패 고객사 (이메일 발송 실패)", sendFailures);
    appendReasonSection(sb, "⚪ 수신자 없음", notSent);

    return sb.toString();
  }

  /** 고객사명 + device 명단(없으면 reason) 형태의 텍스트 명단 섹션을 추가한다. */
  private static void appendListSection(StringBuilder sb, String title,
                                        List<WeeklyReportDispatchOutcome> outcomes, String deviceLabel) {
    if (outcomes.isEmpty()) {
      return;
    }
    sb.append("\n").append(title).append(" — ").append(outcomes.size()).append("곳\n");
    int idx = 1;
    for (WeeklyReportDispatchOutcome o : outcomes) {
      sb.append(idx++).append(". ").append(o.getClientName());
      if (!o.getUndetectedDevices().isEmpty()) {
        sb.append(" — ").append(deviceLabel).append(": ").append(String.join(", ", o.getUndetectedDevices()));
      } else if (o.getReason() != null) {
        sb.append(" — ").append(o.getReason());
      }
      sb.append("\n");
    }
  }

  /** 고객사명 + reason 형태의 텍스트 명단 섹션을 추가한다(발송 실패·수신자 없음). */
  private static void appendReasonSection(StringBuilder sb, String title,
                                          List<WeeklyReportDispatchOutcome> outcomes) {
    if (outcomes.isEmpty()) {
      return;
    }
    sb.append("\n").append(title).append(" — ").append(outcomes.size()).append("곳\n");
    int idx = 1;
    for (WeeklyReportDispatchOutcome o : outcomes) {
      sb.append(idx++).append(". ").append(o.getClientName()).append(" — ").append(o.getReason()).append("\n");
    }
  }

  // Slack Block Kit 제약: section mrkdwn 최대 3000자, 메시지당 블록 최대 50개.
  private static final int SECTION_TEXT_LIMIT = 2900;
  private static final int MAX_BLOCKS = 48;

  /**
   * 순수 함수 — 발송 결과 집계를 Slack Block Kit 블록 배열로 변환한다(가독성 개선, 담당자 답변 4-b).
   * 긴 명단은 3000자 제한에 걸리지 않도록 여러 section 블록으로 분할한다.
   */
  static List<Map<String, Object>> buildBlocks(WeeklyReportDispatchSummary summary, String environment) {
    List<WeeklyReportDispatchOutcome> dataIncomplete = summary.byCategory(Category.SENT_DATA_INCOMPLETE);
    List<WeeklyReportDispatchOutcome> sendFailures = summary.byCategory(Category.SEND_FAILURE);
    List<WeeklyReportDispatchOutcome> notSent = summary.byCategory(Category.NOT_SENT);
    List<WeeklyReportDispatchOutcome> skippedNoData = summary.byCategory(Category.SKIPPED_NO_DATA);
    List<WeeklyReportDispatchOutcome> skippedUnassigned = summary.byCategory(Category.SKIPPED_UNASSIGNED);

    // 이메일이 나간 건 모두 발송 성공으로 집계한다(SUCCESS + 부분 데이터 미수집). 부분 데이터 미수집은 그 하위에 별도 안내(FSIF-1450).
    int sentCount = summary.countByCategory(Category.SUCCESS) + dataIncomplete.size();
    // 미발송 = 수신자 없음 + 데이터 미수집 + 판정 제외 + 발송 실패(2026-07-14 피드백 재분류).
    int notSentCount = notSent.size() + skippedNoData.size() + skippedUnassigned.size() + sendFailures.size();

    List<Map<String, Object>> blocks = new ArrayList<>();
    blocks.add(header("📊 주간 리포트 발송 결과 [" + environment + "]"));

    String overview = "*🗓️ 기간:* " + summary.getStartDate() + " ~ " + summary.getEndDate() + "\n"
        + "*• 발송 성공:* " + sentCount + "\n"
        + "   └ 그 중 부분 데이터 미수집(device 지표만 비어있는 고객사): " + dataIncomplete.size() + "\n"
        + "*• 미발송:* " + notSentCount + "\n"
        + "   └ 그 중 수신자 없음(수신자 0명): " + notSent.size() + "\n"
        + "   └ 그 중 데이터 미수집(job이 있으나 데이터 없음): " + skippedNoData.size() + "\n"
        + "   └ 그 중 판정 제외(prometheusJob 미설정): " + skippedUnassigned.size() + "\n"
        + "   └ 기타 오류로 인한 발송 실패(SMTP 실패): " + sendFailures.size();
    blocks.add(section(overview));

    // 디버깅용 사유별 명단(담당자 답변 4). 판정 제외 device 단위 ℹ️ 섹션은 고객사 단위 미발송 카운트로 대체되어 제거됨.
    addListSection(blocks, "🟡 발송됨 · 부분 데이터 미수집 고객사 — " + dataIncomplete.size() + "곳",
        deviceLines(dataIncomplete, "데이터 미수집 디바이스"));
    addListSection(blocks, "🚫 데이터 미수집으로 미발송한 고객사 — " + skippedNoData.size() + "곳",
        deviceLines(skippedNoData, "미수집 디바이스"));
    addListSection(blocks, "🟣 판정 제외로 미발송한 고객사 — " + skippedUnassigned.size() + "곳",
        deviceLines(skippedUnassigned, "판정 제외 디바이스"));
    addListSection(blocks, "🟠 발송 실패 고객사 (이메일 발송 실패) — " + sendFailures.size() + "곳",
        reasonLines(sendFailures));
    addListSection(blocks, "⚪ 수신자 없음 — " + notSent.size() + "곳",
        reasonLines(notSent));

    return blocks;
  }

  /** 고객사명 + device 명단(없으면 reason) 형태의 명단 라인 목록. */
  private static List<String> deviceLines(List<WeeklyReportDispatchOutcome> outcomes, String deviceLabel) {
    List<String> lines = new ArrayList<>();
    int idx = 1;
    for (WeeklyReportDispatchOutcome o : outcomes) {
      String detail = o.getUndetectedDevices().isEmpty()
          ? o.getReason()
          : deviceLabel + ": " + String.join(", ", o.getUndetectedDevices());
      lines.add((idx++) + ". " + o.getClientName() + " — " + detail);
    }
    return lines;
  }

  /** 고객사명 + reason 형태의 명단 라인 목록(발송 실패·수신자 없음). */
  private static List<String> reasonLines(List<WeeklyReportDispatchOutcome> outcomes) {
    List<String> lines = new ArrayList<>();
    int idx = 1;
    for (WeeklyReportDispatchOutcome o : outcomes) {
      lines.add((idx++) + ". " + o.getClientName() + " — " + o.getReason());
    }
    return lines;
  }

  /** 굵은 헤더 + 명단을 divider 로 구분해 추가한다. 긴 명단은 여러 section 블록으로 분할(3000자 제한 회피). */
  private static void addListSection(List<Map<String, Object>> blocks, String title, List<String> lines) {
    if (lines.isEmpty()) {
      return;
    }
    // divider + title + 본문 최소 1블록이 들어갈 여유가 없으면 divider·title 만 남기지 않고 통째로 생략한다
    // (초과분은 text fallback 으로 전달). 빈 제목 블록이 남는 문제도 함께 방지.
    if (blocks.size() > MAX_BLOCKS - 3) {
      return;
    }
    blocks.add(divider());
    blocks.add(section("*" + title + "*"));

    StringBuilder chunk = new StringBuilder();
    for (String line : lines) {
      // 단일 라인 하나가 상한을 넘으면 여러 라인처럼 뭉치지 못해 그대로 section 3000자 제한을 초과,
      // payload 전체가 Slack 에 거부(400)되어 노티가 통째로 소실된다. 누적분을 먼저 flush 한 뒤
      // 라인 자체를 상한 이하 조각으로 하드 분할한다(FSIF-1437 리뷰 반영 — 대형 고객사 단일 라인 오버플로).
      if (line.length() > SECTION_TEXT_LIMIT) {
        if (chunk.length() > 0) {
          if (blocks.size() >= MAX_BLOCKS) {
            return;
          }
          blocks.add(section(chunk.toString()));
          chunk.setLength(0);
        }
        for (int i = 0; i < line.length(); i += SECTION_TEXT_LIMIT) {
          if (blocks.size() >= MAX_BLOCKS) {
            return;
          }
          blocks.add(section(line.substring(i, Math.min(i + SECTION_TEXT_LIMIT, line.length()))));
        }
        continue;
      }
      if (chunk.length() + line.length() + 1 > SECTION_TEXT_LIMIT && chunk.length() > 0) {
        if (blocks.size() >= MAX_BLOCKS) {
          return;
        }
        blocks.add(section(chunk.toString()));
        chunk.setLength(0);
      }
      if (chunk.length() > 0) {
        chunk.append("\n");
      }
      chunk.append(line);
    }
    if (chunk.length() > 0 && blocks.size() < MAX_BLOCKS) {
      blocks.add(section(chunk.toString()));
    }
  }

  private static Map<String, Object> header(String text) {
    Map<String, Object> textNode = new LinkedHashMap<>();
    textNode.put("type", "plain_text");
    // header 는 plain_text 만 허용하고 150자 제한. 환경 태그 포함 타이틀은 항상 그 이내.
    textNode.put("text", text.length() > 150 ? text.substring(0, 150) : text);
    textNode.put("emoji", true);
    Map<String, Object> block = new LinkedHashMap<>();
    block.put("type", "header");
    block.put("text", textNode);
    return block;
  }

  private static Map<String, Object> section(String mrkdwn) {
    Map<String, Object> textNode = new LinkedHashMap<>();
    textNode.put("type", "mrkdwn");
    textNode.put("text", mrkdwn);
    Map<String, Object> block = new LinkedHashMap<>();
    block.put("type", "section");
    block.put("text", textNode);
    return block;
  }

  private static Map<String, Object> divider() {
    Map<String, Object> block = new LinkedHashMap<>();
    block.put("type", "divider");
    return block;
  }

  /** SlackService 와 동일하게 service.api.service.url 문자열로 환경을 추론한다. */
  static String resolveEnvironment(String serviceApiUrl) {
    String url = serviceApiUrl == null ? "" : serviceApiUrl;
    if (url.contains("dev")) {
      return "DEV";
    } else if (url.contains("qa")) {
      return "QA";
    } else if (url.contains("local")) {
      return "LOCAL";
    } else {
      return "PROD";
    }
  }

  private void send(String text, List<Map<String, Object>> blocks) {
    try {
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      // text 는 Block Kit 미지원 클라이언트를 위한 fallback(및 알림 프리뷰)로 함께 싣는다.
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("text", text);
      body.put("blocks", blocks);
      String payload = objectMapper.writeValueAsString(body);
      restTemplate.postForEntity(webhookUrl, new HttpEntity<>(payload, headers), String.class);
      log.info("Sent weekly report summary notification to Slack.");
    } catch (Exception e) {
      log.error("Failed to send weekly report summary notification: {}", e.getMessage(), e);
    }
  }
}
