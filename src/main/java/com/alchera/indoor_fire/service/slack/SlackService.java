package com.alchera.indoor_fire.service.slack;

import com.alchera.indoor_fire.dto.internal.DemoUploadAuditDeviceDto;
import com.alchera.indoor_fire.dto.internal.VersionCheckResultDto;
import com.alchera.indoor_fire.util.time.KstTime;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SlackService {

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  @Value("${service.api.service.url}")
  private String SERVICE_API_URL;

  @Value("${slack.webhook.url}")
  private String webhookUrl;

  @Value("${slack.webhook.url.demo}")
  private String webhookUrlDemo;

  @Value("${slack.webhook.url.beta}")
  private String webhookUrlBeta;

  @Value("${slack.version.webhook.url:}")
  private String versionWebhookUrl;

  @Value("${slack.webhook.monitoring.url:}")
  private String monitoringWebhookUrl;

  // 실시간 업로드 옵션 일일 감사(FSIF-1453) 전용 incoming webhook.
  // application.properties 에 이슈 제시 URL 이 기본값으로 커밋돼 있어(담당자 #4 결정) 정상 경로에선 항상 채워진다.
  // 값이 비어 있으면(프로퍼티를 명시적으로 비운 경우) init()/발송 경로에서 ERROR 후 skip 한다.
  @Value("${slack.webhook.url.audit:}")
  private String auditWebhookUrl;

  // 감사 알림에서 CS 실무자를 호출할 채널/그룹 멘션. 기본은 채널 전체 멘션.
  // 특정 usergroup(<!subteam^ID>)이나 채널(<!channel>)로 override 가능.
  @Value("${slack.webhook.audit.mention:<!channel>}")
  private String auditMention;

  @Value("${slack.channel:}")
  private String defaultChannel;

  // [FSIF-1483] Slack 발송은 타임아웃 있는 slackRestTemplate 을 주입받는다(공용 무제한 빈 대신).
  // @RequiredArgsConstructor 대신 명시 생성자를 쓰는 이유: lombok.config 에 copyableAnnotations
  // 설정이 없어 @Qualifier 가 생성자 파라미터로 복사되지 않기 때문(InferenceService 와 동일 패턴).
  public SlackService(@Qualifier("slackRestTemplate") RestTemplate restTemplate, ObjectMapper objectMapper) {
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  @PostConstruct
  public void init() {
    // audit webhook 은 application.properties 에 기본값이 커밋돼 있어 정상적으로는 채워진다.
    // 다만 프로퍼티가 명시적으로 비워지면 감사 알림이 매일 조용히 skip 되므로,
    // 그 경우엔 기동 시 1회 ERROR 로 크게 남겨 배포 릴리스 게이트에서 즉시 감지되게 한다. (FSIF-1453)
    if (auditWebhookUrl == null || auditWebhookUrl.isEmpty()) {
      log.error("slack.webhook.url.audit is empty. "
          + "Demo upload daily audit alerts will be SKIPPED silently until a non-empty webhook is set.");
    }
  }

  /**
   * 기본 채널에 메시지 전송
   */
  public void sendMessage(String message, boolean isBeta) {
    sendMessage(defaultChannel, message, isBeta, false);
  }

  /**
   * 기본 채널에 메시지 전송 (데모 모드 지원)
   */
  public void sendMessage(String message, boolean isBeta, boolean isDemoMode) {
    sendMessage(defaultChannel, message, isBeta, isDemoMode);
  }

  /**
   * 특정 채널에 메시지 전송
   */
  public void sendMessage(String channel, String message, boolean isBeta) {
    sendMessage(channel, message, isBeta, false);
  }

  /**
   * 특정 채널에 메시지 전송 (데모 모드 지원)
   */
  public void sendMessage(String channel, String message, boolean isBeta, boolean isDemoMode) {
    try {
      Map<String, Object> payload = new HashMap<>();
      payload.put("text", message);

      // 채널이 지정된 경우 추가 (webhook이 기본 채널이 아닌 다른 채널로 보내려면)
      if (channel != null && !channel.isEmpty() && !channel.equals(defaultChannel)) {
        payload.put("channel", channel);
      }

      sendWebhookMessage(payload, isBeta, isDemoMode);
      log.info("Slack 메시지 전송 성공: channel={}, message={}", channel, message);

    } catch (Exception e) {
      log.error("Slack 메시지 전송 중 오류 발생", e);
      throw new RuntimeException("Slack 메시지 전송 중 오류 발생", e);
    }
  }

  /**
   * 에러 알림 메시지 전송 (빨간색 강조)
   */
  public void sendErrorMessage(String channel, String errorMessage, boolean isBeta) {
    String formattedMessage = "🚨 *ERROR ALERT* 🚨\n```\n" + errorMessage + "\n```";
    sendMessage(channel, formattedMessage, isBeta);
  }

  /**
   * 성공 알림 메시지 전송 (초록색 강조)
   */
  public void sendSuccessMessage(String channel, String successMessage, boolean isBeta) {
    String formattedMessage = "✅ *SUCCESS* ✅\n" + successMessage;
    sendMessage(channel, formattedMessage, isBeta);
  }

  /**
   * 경고 알림 메시지 전송 (노란색 강조)
   */
  public void sendWarningMessage(String channel, String warningMessage, boolean isBeta) {
    String formattedMessage = "⚠️ *WARNING* ⚠️\n" + warningMessage;
    sendMessage(channel, warningMessage, isBeta);
  }

  /**
   * 정보 알림 메시지 전송
   */
  public void sendInfoMessage(String channel, String infoMessage, boolean isBeta) {
    String formattedMessage = "ℹ️ *INFO* ℹ️\n" + infoMessage;
    sendMessage(channel, formattedMessage, isBeta);
  }

  /**
   * 블록 형태의 리치 메시지 전송 (Attachments 방식으로 변경)
   */
  public void sendRichMessage(String channel, String title, String message, String color, boolean isBeta) {
    try {
      Map<String, Object> attachment = new HashMap<>();
      attachment.put("title", title);
      attachment.put("text", message);
      attachment.put("color", color);
      attachment.put("ts", System.currentTimeMillis() / 1000);

      Map<String, Object> payload = new HashMap<>();
      payload.put("attachments", List.of(attachment));

      if (channel != null && !channel.isEmpty() && !channel.equals(defaultChannel)) {
        payload.put("channel", channel);
      }

      sendWebhookMessage(payload, isBeta);
      log.info("Slack 리치 메시지 전송 성공: channel={}, title={}", channel, title);

    } catch (Exception e) {
      log.error("Slack 리치 메시지 전송 중 오류 발생", e);
      throw new RuntimeException("Slack 리치 메시지 전송 중 오류 발생", e);
    }
  }

  /**
   * 개발/운영 환경에 따른 조건부 메시지 전송
   */
  public void sendConditionalMessage(String message, String environment, boolean isBeta) {
    if ("production".equalsIgnoreCase(environment)) {
      sendMessage("#alerts", "🚨 [PROD] " + message, isBeta);
    } else {
      sendMessage("#dev-alerts", "🔧 [DEV] " + message, isBeta);
    }
  }

  /**
   * 화재 감지 알림 메시지 전송
   */
  public void sendFireDetectionAlert(String clientName, String clientCode, String clientId,
      String cameraName, String cameraId,
      Double fireConfidence, Double smokeConfidence,
      String vlmDescription, Double vlmConfidence, LocalDateTime detectionTime, boolean isBeta) {
    sendFireDetectionAlert(clientName, clientCode, clientId, cameraName, cameraId,
        fireConfidence, smokeConfidence, vlmDescription, vlmConfidence, detectionTime, isBeta, false);
  }

  /**
   * 화재 감지 알림 메시지 전송 (데모 모드 지원)
   */
  public void sendFireDetectionAlert(String clientName, String clientCode, String clientId,
      String cameraName, String cameraId,
      Double fireConfidence, Double smokeConfidence,
      String vlmDescription, Double vlmConfidence, LocalDateTime detectionTime, boolean isBeta, boolean isDemoMode) {

    String channel = defaultChannel;
    String environment = getEnvironmentFromUrl();

    // 메시지 구성
    String message = String.format("""
        🚨 *화재 감지 알림*

        🏢 **고객사**: %s (%s, ID: %s)
        📹 **카메라**: %s (ID: %s)

        📊 **감지 결과**:
        🔥 화재 신뢰도: %.2f%% (%.6f)
        💨 연기 신뢰도: %.2f%% (%.6f)
        🤖 VLM 분석: %s (신뢰도: %.2f%%, 원본: %.6f)

        ⏰ **감지 시간**: %s
        🖥️ **감지 환경**: %s %s
        """,
        clientCode, clientName, clientId,
        cameraName, cameraId,
        fireConfidence * 100,
        fireConfidence,
        smokeConfidence * 100,
        smokeConfidence,
        vlmDescription,
        vlmConfidence * 100, vlmConfidence,
        detectionTime.plusHours(9).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
        getEnvironmentIcon(environment), environment);

    sendMessage(channel, message, isBeta, isDemoMode);
  }

  /**
   * 화재 감지 알림 (리치 Attachment 형태로 변경)
   */
  @SuppressWarnings("unchecked")
  public void sendFireDetectionRichAlert(String clientName, String clientCode, String clientId,
      String cameraName, String cameraId,
      Double fireConfidence, Double smokeConfidence,
      String vlmDescription, Double vlmConfidence, LocalDateTime detectionTime,
      String imageUrl, boolean isBeta) {
    sendFireDetectionRichAlert(clientName, clientCode, clientId, cameraName, cameraId,
        fireConfidence, smokeConfidence, vlmDescription, vlmConfidence, detectionTime,
        imageUrl, isBeta, false, false);
  }

  /**
   * 화재 감지 알림 (리치 Attachment 형태로 변경) - HITL 여부 포함
   */
  @SuppressWarnings("unchecked")
  public void sendFireDetectionRichAlert(String clientName, String clientCode, String clientId,
      String cameraName, String cameraId,
      Double fireConfidence, Double smokeConfidence,
      String vlmDescription, Double vlmConfidence, LocalDateTime detectionTime,
      String imageUrl, boolean isBeta, boolean isHitlEvent) {
    sendFireDetectionRichAlert(clientName, clientCode, clientId, cameraName, cameraId,
        fireConfidence, smokeConfidence, vlmDescription, vlmConfidence, detectionTime,
        imageUrl, isBeta, isHitlEvent, false);
  }

  /**
   * 화재 감지 알림 (리치 Attachment 형태로 변경) - HITL 여부 및 데모 모드 포함
   */
  @SuppressWarnings("unchecked")
  public void sendFireDetectionRichAlert(String clientName, String clientCode, String clientId,
      String cameraName, String cameraId,
      Double fireConfidence, Double smokeConfidence,
      String vlmDescription, Double vlmConfidence, LocalDateTime detectionTime,
      String imageUrl, boolean isBeta, boolean isHitlEvent, boolean isDemoMode) {

    String channel = defaultChannel;
    String environment = getEnvironmentFromUrl();

    try {
      // 메인 attachment
      Map<String, Object> attachment = new HashMap<>();
      String titlePrefix = isHitlEvent ? "👤 [HITL 검토] 화재 감지 알림" : "🤖 [AI 모델] 화재 감지 알림";
      attachment.put("title", String.format("%s [%s]", titlePrefix, environment));

      // 이미지가 있는 경우 썸네일로 추가
      if (imageUrl != null && !imageUrl.isEmpty()) {
        attachment.put("image_url", imageUrl);
      }

      // 처리 방식 필드 추가
      String processingMethod = isHitlEvent
          ? "⚠️ 사람이 검토 후 확정된 화재 이벤트입니다"
          : "🤖 AI 모델이 자동으로 감지한 화재 이벤트입니다";

      // 필드 구성
      Map<String, Object>[] fields = new Map[] {
          createField("처리 방식", processingMethod, false),
          createField("고객사", String.format("%s (%s)", clientCode, clientName), true),
          createField("고객사 ID", clientId, true),
          createField("카메라", cameraName, true),
          createField("카메라 ID", cameraId, true),
          createField("화재 신뢰도", String.format("🔥 %.2f%% (%.6f)", fireConfidence * 100, fireConfidence), true),
          createField("연기 신뢰도", String.format("💨 %.2f%% (%.6f)", smokeConfidence * 100, smokeConfidence), true),
          createField("VLM 분석",
              String.format("%s\n신뢰도: %.2f%% (%.6f)", vlmDescription, vlmConfidence * 100, vlmConfidence), false),
          createField("감지 정보", String.format("🖥️ 환경: %s | ⏰ 시간: %s",
              environment,
              detectionTime.plusHours(9).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))),
              false)
      };

      // 이미지 URL이 있는 경우 조회 링크 필드 추가
      if (imageUrl != null && !imageUrl.isEmpty()) {
        Map<String, Object>[] updatedFields = new Map[fields.length + 1];
        System.arraycopy(fields, 0, updatedFields, 0, fields.length);
        updatedFields[fields.length] = createField("🖼️ 이미지 조회",
            String.format("<%s|이미지 보기>", imageUrl), false);
        fields = updatedFields;
      }

      attachment.put("fields", fields);
      attachment.put("ts", System.currentTimeMillis() / 1000);

      Map<String, Object> payload = new HashMap<>();
      payload.put("attachments", List.of(attachment));

      if (channel != null && !channel.isEmpty() && !channel.equals(defaultChannel)) {
        payload.put("channel", channel);
      }

      sendWebhookMessage(payload, isBeta, isDemoMode);
      log.info("화재 감지 리치 알림 전송 성공: client={}, camera={}, environment={}, imageUrl={}",
          clientName, cameraName, environment, imageUrl);

    } catch (Exception e) {
      log.error("화재 감지 리치 알림 전송 중 오류 발생", e);
      // 리치 메시지 실패시 일반 메시지로 대체
      sendFireDetectionAlert(clientName, clientCode, clientId, cameraName, cameraId,
          fireConfidence, smokeConfidence, vlmDescription, vlmConfidence, detectionTime, isBeta, isDemoMode);
    }
  }

  /**
   * 웹훅으로 메시지 전송하는 공통 메서드 (기존 메서드 - 하위 호환성 유지)
   */
  private void sendWebhookMessage(Map<String, Object> payload, boolean isBeta) {
    sendWebhookMessage(payload, isBeta, false);
  }

  /**
   * 웹훅으로 메시지 전송하는 공통 메서드 (데모 모드 지원)
   */
  private void sendWebhookMessage(Map<String, Object> payload, boolean isBeta, boolean isDemoMode) {
    try {
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);

      String jsonPayload = objectMapper.writeValueAsString(payload);
      HttpEntity<String> request = new HttpEntity<>(jsonPayload, headers);

      // URL 선택 우선순위:
      // 1. isDemoMode가 true면 demo URL 사용
      // 2. isBeta가 true면 beta URL 사용  
      // 3. 둘 다 false면 일반 URL 사용
      String webhookUrl;
      if (isDemoMode) {
        webhookUrl = this.webhookUrlDemo;
        log.debug("Using demo webhook URL");
      } else if (isBeta) {
        webhookUrl = this.webhookUrlBeta;
        log.debug("Using beta webhook URL");
      } else {
        webhookUrl = this.webhookUrl;
        log.debug("Using production webhook URL");
      }

      ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);

      if (!response.getStatusCode().is2xxSuccessful()) {
        throw new RuntimeException("Slack 웹훅 요청 실패: " + response.getStatusCode());
      }

    } catch (JsonProcessingException e) {
      log.error("JSON 변환 오류", e);
      throw new RuntimeException("JSON 변환 오류", e);
    } catch (Exception e) {
      log.error("웹훅 메시지 전송 오류", e);
      throw new RuntimeException("웹훅 메시지 전송 오류", e);
    }
  }

  /**
   * Attachment 필드 생성 헬퍼 메서드
   */
  private Map<String, Object> createField(String title, String value, boolean isShort) {
    Map<String, Object> field = new HashMap<>();
    field.put("title", title);
    field.put("value", value);
    field.put("short", isShort);
    return field;
  }

  /**
   * 화재 신뢰도에 따른 색상 결정
   */
  private String getAlertColor(Double fireConfidence, Double smokeConfidence) {
    double maxConfidence = Math.max(fireConfidence != null ? fireConfidence : 0.0,
        smokeConfidence != null ? smokeConfidence : 0.0);

    if (maxConfidence >= 0.8) {
      return "danger"; // 빨간색
    } else if (maxConfidence >= 0.5) {
      return "warning"; // 노란색
    } else {
      return "good"; // 초록색
    }
  }

  private String getServiceRedirectUrl() {
    if (SERVICE_API_URL.contains("dev")) {
      return "https://dev-firescout.example.com";
    } else if (SERVICE_API_URL.contains("qa")) {
      return "https://qa-firescout.example.com";
    } else if (SERVICE_API_URL.contains("local")) {
      return "http://localhost:8080"; // 로컬 개발 환경
    } else {
      return "https://firescout.example.com";
    }
  }

  /**
   * 환경 정보 추출
   */
  private String getEnvironmentFromUrl() {
    if (SERVICE_API_URL.contains("dev")) {
      return "DEV";
    } else if (SERVICE_API_URL.contains("qa")) {
      return "QA";
    } else if (SERVICE_API_URL.contains("local")) {
      return "LOCAL";
    } else {
      return "PROD";
    }
  }

  /**
   * 환경별 아이콘 반환 (2026-02-20: 원형 아이콘 사용 중단)
   * 
   * @deprecated 원형 아이콘을 더 이상 사용하지 않음
   */
  @Deprecated
  private String getEnvironmentIcon(String environment) {
    return ""; // 빈 문자열 반환
  }

  /**
   * 모니터링 채널(slack.webhook.monitoring.url)로 단순 텍스트 메시지 전송.
   * URL 미설정 시 조용히 skip 한다. 전송 실패가 호출측 흐름을 막지 않도록 예외를 삼킨다.
   */
  public void sendMonitoringMessage(String message) {
    if (monitoringWebhookUrl == null || monitoringWebhookUrl.isEmpty()) {
      log.warn("Monitoring webhook URL is not configured. Skipping monitoring notification.");
      return;
    }
    Map<String, Object> payload = new HashMap<>();
    payload.put("text", message);
    sendSlackWebhook(monitoringWebhookUrl, payload);
  }

  /**
   * 실시간 업로드 옵션 일일 감사 알림 전송(FSIF-1453).
   *
   * is_captured_image_upload 가 켜진 device 목록을 CS 실무자(채널/그룹 멘션)에게 알린다.
   * ON device 가 0대여도 '이상 없음' 리포트를 매일 발송해 감사 자체가 매일 돌았음을 남긴다.
   * 환경 라벨(QA/PROD)은 기존 getEnvironmentFromUrl() 을 재사용한다.
   */
  public void sendDemoUploadAuditAlert(List<DemoUploadAuditDeviceDto> devices) {
    if (auditWebhookUrl == null || auditWebhookUrl.isEmpty()) {
      log.error("Audit webhook URL (slack.webhook.url.audit) is empty. "
          + "Skipping demo upload audit notification — restore a non-empty webhook to re-enable the safeguard.");
      return;
    }

    String environment = getEnvironmentFromUrl();
    // 운영 컨테이너 JVM 은 UTC 이므로, '(KST)' 로 표기되는 실행 시각도 KST 벽시계로 맞춘다. (FSIF-1453)
    String message = buildDemoUploadAuditMessage(devices, environment, auditMention,
        LocalDateTime.now(KstTime.KST));

    Map<String, Object> payload = new HashMap<>();
    payload.put("text", message);

    sendSlackWebhook(auditWebhookUrl, payload);
    log.info("Demo upload audit alert sent: environment={}, deviceCount={}",
        environment, devices == null ? 0 : devices.size());
  }

  /**
   * 실시간 업로드 옵션 감사 알림 본문 구성. (순수 로직 — 단위 테스트 대상)
   *
   * @param mention CS 실무자 연결용 채널/그룹 멘션. ON device 가 있을 때만 본문에 포함한다.
   * @param runTime KST 기준 감사 실행 시각(표시용).
   */
  static String buildDemoUploadAuditMessage(List<DemoUploadAuditDeviceDto> devices,
      String environment, String mention, LocalDateTime runTime) {
    String header = String.format("🕵️ *[%s] 실시간 업로드 옵션 일일 감사*", environment);
    String stamp = "🗓️ " + runTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " (KST)";

    if (devices == null || devices.isEmpty()) {
      return String.join("\n",
          header,
          stamp,
          "",
          "✅ 실시간 업로드 옵션이 켜진 device 가 없습니다. (이상 없음)");
    }

    StringBuilder sb = new StringBuilder();
    sb.append(header).append("\n").append(stamp).append("\n\n");
    sb.append(String.format("⚠️ 실시간 업로드 옵션이 켜진 device %d대가 발견되었습니다.", devices.size()));
    if (mention != null && !mention.isBlank()) {
      sb.append(" ").append(mention);
    }
    sb.append("\n시연 종료 후 방치된 옵션인지 확인하고, 불필요하면 아래 device 의 업로드 옵션을 꺼주세요.\n\n");

    for (DemoUploadAuditDeviceDto d : devices) {
      String name = blankToDash(d.getDeviceName());
      String desc = d.getDeviceDescription() == null || d.getDeviceDescription().isBlank()
          ? "(설명 없음)"
          : d.getDeviceDescription();
      sb.append(String.format("• *%s* — %s", name, desc));
      if (d.getClientName() != null && !d.getClientName().isBlank()) {
        sb.append(String.format(" (고객사: %s)", d.getClientName()));
      }
      if (d.getImageCaptureInterval() != null) {
        sb.append(String.format(" · 캡처 주기: %d초", d.getImageCaptureInterval()));
      }
      sb.append("\n");
    }

    sb.append("\n📌 *조치*: Backoffice 옵션 관리에서 해당 device 의 '실시간 업로드' 옵션을 OFF 로 변경해 주세요.");
    return sb.toString();
  }

  private static String blankToDash(String v) {
    return (v == null || v.isBlank()) ? "-" : v;
  }

  /**
   * Send notification about outdated device versions
   */
  public void sendOutdatedVersionAlert(List<VersionCheckResultDto> outdatedDevices) {
    if (versionWebhookUrl == null || versionWebhookUrl.isEmpty()) {
      log.warn("Version webhook URL is not configured. Skipping version alert notification.");
      return;
    }

    try {
      Map<String, Object> payload = createVersionAlertPayload(outdatedDevices);
      sendSlackWebhook(versionWebhookUrl, payload);
      log.info("Successfully sent version alert to Slack for {} outdated devices", outdatedDevices.size());
    } catch (Exception e) {
      log.error("Failed to send version alert to Slack: {}", e.getMessage(), e);
    }
  }

  private Map<String, Object> createVersionAlertPayload(List<VersionCheckResultDto> outdatedDevices) {
    Map<String, Object> payload = new HashMap<>();

    // Group by service target
    Map<String, List<VersionCheckResultDto>> groupedByTarget = outdatedDevices.stream()
        .collect(Collectors.groupingBy(d -> d.getServiceTarget().toString()));

    List<Map<String, Object>> blocks = new ArrayList<>();

    // Header block
    Map<String, Object> headerBlock = new HashMap<>();
    headerBlock.put("type", "header");
    Map<String, Object> headerText = new HashMap<>();
    headerText.put("type", "plain_text");
    headerText.put("text", "⚠️ 구버전 디바이스 알림");
    headerBlock.put("text", headerText);
    blocks.add(headerBlock);

    // Context block with timestamp
    Map<String, Object> contextBlock = new HashMap<>();
    contextBlock.put("type", "context");
    List<Map<String, Object>> contextElements = new ArrayList<>();
    Map<String, Object> timestampElement = new HashMap<>();
    timestampElement.put("type", "mrkdwn");
    timestampElement.put("text",
        "검사 시간: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    contextElements.add(timestampElement);
    contextBlock.put("elements", contextElements);
    blocks.add(contextBlock);

    // Divider
    Map<String, Object> divider = new HashMap<>();
    divider.put("type", "divider");
    blocks.add(divider);

    // Add sections for each service target
    for (Map.Entry<String, List<VersionCheckResultDto>> entry : groupedByTarget.entrySet()) {
      String serviceTarget = entry.getKey();
      List<VersionCheckResultDto> devices = entry.getValue();

      // Service target header
      Map<String, Object> targetSection = new HashMap<>();
      targetSection.put("type", "section");
      Map<String, Object> targetText = new HashMap<>();
      targetText.put("type", "mrkdwn");
      targetText.put("text", String.format("*%s* (%d개 디바이스)", serviceTarget, devices.size()));
      targetSection.put("text", targetText);
      blocks.add(targetSection);

      // Device details
      for (VersionCheckResultDto device : devices) {
        Map<String, Object> deviceSection = new HashMap<>();
        deviceSection.put("type", "section");
        Map<String, Object> deviceText = new HashMap<>();
        deviceText.put("type", "mrkdwn");

        String deviceInfo = String.format("• *%s* (%s)\n  현재: `%s` → 최신: `%s`\n  고객사: %s (%s)",
            device.getDeviceName(),
            device.getDeviceId().toString().substring(0, 8),
            device.getCurrentVersion(),
            device.getLatestVersion(),
            device.getClientName(),
            device.getClientCode());

        deviceText.put("text", deviceInfo);
        deviceSection.put("text", deviceText);
        blocks.add(deviceSection);
      }

      // Add divider between service targets
      blocks.add(divider);
    }

    // Summary section
    Map<String, Object> summarySection = new HashMap<>();
    summarySection.put("type", "section");
    Map<String, Object> summaryText = new HashMap<>();
    summaryText.put("type", "mrkdwn");
    summaryText.put("text", String.format("*총 %d개의 디바이스가 업데이트가 필요합니다.*", outdatedDevices.size()));
    summarySection.put("text", summaryText);
    blocks.add(summarySection);

    payload.put("blocks", blocks);
    return payload;
  }

  private void sendSlackWebhook(String webhookUrl, Map<String, Object> payload) {
    try {
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);

      String jsonPayload = objectMapper.writeValueAsString(payload);
      HttpEntity<String> request = new HttpEntity<>(jsonPayload, headers);

      ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);

      if (!response.getStatusCode().is2xxSuccessful()) {
        log.error("Failed to send Slack message. Status: {}, Body: {}",
            response.getStatusCode(), response.getBody());
      }
    } catch (JsonProcessingException e) {
      log.error("Failed to serialize Slack payload: {}", e.getMessage(), e);
    } catch (Exception e) {
      log.error("Failed to send Slack webhook: {}", e.getMessage(), e);
    }
  }
}