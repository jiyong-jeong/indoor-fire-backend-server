package com.alchera.indoor_fire.service.threshold;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport.CameraDelta;
import com.alchera.indoor_fire.dto.threshold.AutoThresholdDailyReport.ClientCount;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Auto Threshold 일일 상승 요약을 전용 Slack webhook 으로 발송한다(FSIF-1478 후속).
 *
 * - 채널: {@code slack.webhook.auto-threshold-daily-report.url} (env override, 빈 값이면 skip)
 * - 타이틀에 환경 라벨(PROD/QA/DEV/LOCAL)을 붙인다.
 * - {@link WeeklyReportSummaryNotifier} 와 동일하게 Block Kit + text fallback 을 함께 싣는다.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutoThresholdDailyReportNotifier {

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  @Value("${slack.webhook.auto-threshold-daily-report.url:}")
  private String webhookUrl;

  @Value("${service.api.service.url:}")
  private String serviceApiUrl;

  /** @return 실제 발송 성공 시 true, webhook 미설정 또는 전송 실패 시 false. */
  public boolean notifySummary(AutoThresholdDailyReport summary) {
    if (webhookUrl == null || webhookUrl.isBlank()) {
      log.warn("Auto threshold summary webhook URL is not configured. Skipping notification.");
      return false;
    }
    String environment = resolveEnvironment(serviceApiUrl);
    return send(buildMessage(summary, environment), buildBlocks(summary, environment));
  }

  /** 발송 없이 텍스트 미리보기만 만든다(포맷 검수·수동 확인용). */
  public String previewText(AutoThresholdDailyReport summary) {
    return buildMessage(summary, resolveEnvironment(serviceApiUrl));
  }

  /** 순수 함수 — 요약을 Slack 메시지 텍스트(Block Kit fallback)로 변환한다. */
  static String buildMessage(AutoThresholdDailyReport s, String environment) {
    StringBuilder sb = new StringBuilder();
    sb.append(":warning: *Auto Threshold 데일리 요약 리포트 [").append(environment).append("]*\n\n");
    sb.append("- Auto Threshold 상승 카메라: ").append(s.camerasUp()).append("대\n");
    sb.append("- Auto Threshold 상승 횟수: ").append(s.steps()).append("회\n");
    sb.append("- Auto Threshold 상승 고객사: ").append(s.clientsAffected()).append("개\n");
    sb.append("- 날짜: ").append(s.date());

    if (s.isEmpty()) {
      return sb.toString();
    }

    if (!s.nearMax().isEmpty()) {
      sb.append("\n\n:no_entry: *상한 근접(≥").append(fmt(AutoThresholdDailyReport.NEAR_MAX_THRESHOLD))
          .append(") — ").append(s.nearMaxTotal()).append("대*");
      int i = 1;
      for (CameraDelta d : s.nearMax()) {
        sb.append("\n").append(i++).append(". ").append(cameraLine(d));
      }
      if (s.omittedNearMax() > 0) {
        sb.append("\n… 외 ").append(s.omittedNearMax()).append("대");
      }
    }

    sb.append("\n\n:small_red_triangle: *Auto Threshold 상승 고객사 및 카메라 목록*");
    int idx = 1;
    for (CameraDelta d : s.topClimbers()) {
      sb.append("\n").append(idx++).append(". ").append(cameraLine(d));
    }
    if (s.omittedCameras() > 0) {
      sb.append("\n… 외 ").append(s.omittedCameras()).append("대 (preview 로 전체 확인)");
    }

    sb.append("\n\n:camera: *고객사별 상승 카메라 목록*");
    for (ClientCount c : s.byClient()) {
      sb.append("\n- ").append(c.clientName()).append(" ").append(c.cameras()).append("대");
    }

    return sb.toString();
  }

  private static String cameraLine(CameraDelta d) {
    String reached = d.reachedMax() ? " ⛔상한" : "";
    return d.clientName() + " / " + d.cameraName() + " / "
        + fmt(d.startThreshold()) + " → " + fmt(d.endThreshold())
        + " (+" + fmt(d.delta()) + ", " + d.steps() + "회 상승)" + reached;
  }

  private static String fmt(double v) {
    return String.format(Locale.US, "%.2f", v);
  }

  // Slack Block Kit 제약: section mrkdwn 최대 3000자, 메시지당 블록 최대 50개.
  private static final int SECTION_TEXT_LIMIT = 2900;
  private static final int MAX_BLOCKS = 48;

  /** 순수 함수 — 요약을 Slack Block Kit 블록 배열로 변환한다. */
  static List<Map<String, Object>> buildBlocks(AutoThresholdDailyReport s, String environment) {
    List<Map<String, Object>> blocks = new ArrayList<>();
    blocks.add(header(":warning: Auto Threshold 데일리 요약 리포트 [" + environment + "]"));

    String overview = "- Auto Threshold 상승 카메라: " + s.camerasUp() + "대\n"
        + "- Auto Threshold 상승 횟수: " + s.steps() + "회\n"
        + "- Auto Threshold 상승 고객사: " + s.clientsAffected() + "개\n"
        + "- 날짜: " + s.date();
    blocks.add(section(overview));

    if (s.isEmpty()) {
      return blocks;
    }

    if (!s.nearMax().isEmpty()) {
      List<String> nearMaxLines = cameraLines(s.nearMax());
      if (s.omittedNearMax() > 0) {
        nearMaxLines.add("… 외 " + s.omittedNearMax() + "대");
      }
      addListSection(blocks, ":no_entry: 상한 근접(≥" + fmt(AutoThresholdDailyReport.NEAR_MAX_THRESHOLD)
          + ") — " + s.nearMaxTotal() + "대", nearMaxLines);
    }
    List<String> climberLines = cameraLines(s.topClimbers());
    if (s.omittedCameras() > 0) {
      climberLines.add("… 외 " + s.omittedCameras() + "대 (preview 로 전체 확인)");
    }
    addListSection(blocks, ":small_red_triangle: Auto Threshold 상승 고객사 및 카메라 목록", climberLines);
    addListSection(blocks, ":camera: 고객사별 상승 카메라 목록", clientLines(s.byClient()));

    return blocks;
  }

  private static List<String> cameraLines(List<CameraDelta> deltas) {
    List<String> lines = new ArrayList<>();
    int idx = 1;
    for (CameraDelta d : deltas) {
      lines.add((idx++) + ". " + cameraLine(d));
    }
    return lines;
  }

  private static List<String> clientLines(List<ClientCount> clients) {
    List<String> lines = new ArrayList<>();
    for (ClientCount c : clients) {
      lines.add("- " + c.clientName() + " " + c.cameras() + "대");
    }
    return lines;
  }

  /** 굵은 헤더 + 명단을 divider 로 구분해 추가한다. 긴 명단은 여러 section 으로 분할(3000자 제한 회피). */
  private static void addListSection(List<Map<String, Object>> blocks, String title, List<String> lines) {
    if (lines.isEmpty()) {
      return;
    }
    if (blocks.size() > MAX_BLOCKS - 3) {
      if (blocks.size() < MAX_BLOCKS) {
        blocks.add(section("_(이하 생략 — 블록 상한 초과)_"));
      }
      return;
    }
    blocks.add(divider());
    blocks.add(section("*" + title + "*"));

    StringBuilder chunk = new StringBuilder();
    for (String line : lines) {
      String safe = line.length() > SECTION_TEXT_LIMIT ? line.substring(0, SECTION_TEXT_LIMIT) : line;
      if (chunk.length() + safe.length() + 1 > SECTION_TEXT_LIMIT && chunk.length() > 0) {
        if (blocks.size() >= MAX_BLOCKS) {
          return;
        }
        blocks.add(section(chunk.toString()));
        chunk.setLength(0);
      }
      if (chunk.length() > 0) {
        chunk.append("\n");
      }
      chunk.append(safe);
    }
    if (chunk.length() > 0 && blocks.size() < MAX_BLOCKS) {
      blocks.add(section(chunk.toString()));
    }
  }

  private static Map<String, Object> header(String text) {
    Map<String, Object> textNode = new LinkedHashMap<>();
    textNode.put("type", "plain_text");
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

  private boolean send(String text, List<Map<String, Object>> blocks) {
    try {
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("text", text);
      body.put("blocks", blocks);
      String payload = objectMapper.writeValueAsString(body);
      restTemplate.postForEntity(webhookUrl, new HttpEntity<>(payload, headers), String.class);
      log.info("Sent auto threshold summary notification to Slack.");
      return true;
    } catch (Exception e) {
      log.error("Failed to send auto threshold summary notification: {}", e.getMessage(), e);
      return false;
    }
  }
}
