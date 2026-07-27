package com.alchera.indoor_fire.controller.internal.slack;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.alchera.indoor_fire.service.slack.SlackService;

@Slf4j
@RestController
public class SlackController {

  private final SlackService slackService;

  public SlackController(SlackService slackService) {
    this.slackService = slackService;
  }

  /**
   * 기본 채널에 메시지 전송
   */
  @PostMapping("/admin/slack/send")
  public ResponseEntity<String> sendMessage(@RequestBody SlackMessageRequest request) {
    try {
      slackService.sendMessage(request.getMessage(), request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("메시지가 성공적으로 전송되었습니다.");
    } catch (Exception e) {
      log.error("메시지 전송 실패", e);
      return ResponseEntity.badRequest().body("메시지 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 특정 채널에 메시지 전송
   */
  @PostMapping("/admin/slack/send/{channel}")
  public ResponseEntity<String> sendMessageToChannel(
      @PathVariable String channel,
      @RequestBody SlackMessageRequest request) {
    try {
      String channelName = channel.startsWith("#") ? channel : "#" + channel;
      slackService.sendMessage(channelName, request.getMessage(),
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("메시지가 " + channelName + " 채널에 성공적으로 전송되었습니다.");
    } catch (Exception e) {
      log.error("메시지 전송 실패", e);
      return ResponseEntity.badRequest().body("메시지 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 에러 알림 전송
   */
  @PostMapping("/admin/slack/error")
  public ResponseEntity<String> sendErrorAlert(@RequestBody SlackMessageRequest request) {
    try {
      slackService.sendErrorMessage("#alerts", request.getMessage(),
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("에러 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("에러 알림 전송 실패", e);
      return ResponseEntity.badRequest().body("에러 알림 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 성공 알림 전송
   */
  @PostMapping("/admin/slack/success")
  public ResponseEntity<String> sendSuccessAlert(@RequestBody SlackMessageRequest request) {
    try {
      slackService.sendSuccessMessage("#general", request.getMessage(),
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("성공 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("성공 알림 전송 실패", e);
      return ResponseEntity.badRequest().body("성공 알림 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 리치 메시지 전송
   */
  @PostMapping("/admin/slack/rich")
  public ResponseEntity<String> sendRichMessage(@RequestBody SlackRichMessageRequest request) {
    try {
      slackService.sendRichMessage(
          request.getChannel() != null ? request.getChannel() : "#general",
          request.getTitle(),
          request.getMessage(),
          request.getColor(),
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("리치 메시지가 전송되었습니다.");
    } catch (Exception e) {
      log.error("리치 메시지 전송 실패", e);
      return ResponseEntity.badRequest().body("리치 메시지 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 테스트용 엔드포인트
   */
  @GetMapping("/admin/slack/test")
  public ResponseEntity<String> testSlack() {
    try {
      slackService.sendMessage("Slack 연동 테스트 메시지입니다! 🎉", false);
      return ResponseEntity.ok("테스트 메시지가 전송되었습니다.");
    } catch (Exception e) {
      log.error("테스트 메시지 전송 실패", e);
      return ResponseEntity.badRequest().body("테스트 실패: " + e.getMessage());
    }
  }

  /**
   * 화재 감지 알림 전송 (일반 메시지)
   */
  @PostMapping("/fire-alert")
  public ResponseEntity<String> sendFireAlert(@RequestBody FireDetectionRequest request) {
    try {
      LocalDateTime detectionTime = request.getDetectionTime() != null ? request.getDetectionTime()
          : LocalDateTime.now();

      slackService.sendFireDetectionAlert(
          request.getClientName(),
          request.getClientCode(),
          request.getClientId(),
          request.getCameraName(),
          request.getCameraId(),
          request.getFireConfidence(),
          request.getSmokeConfidence(),
          request.getVlmDescription(),
          request.getVlmConfidence(),
          detectionTime,
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("화재 감지 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("화재 감지 알림 전송 실패", e);
      return ResponseEntity.badRequest().body("화재 감지 알림 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 화재 감지 리치 알림 전송
   */
  @PostMapping("/fire-alert-rich")
  public ResponseEntity<String> sendFireAlertRich(@RequestBody FireDetectionRequest request) {
    try {

      slackService.sendFireDetectionRichAlert(
          request.getClientName(),
          request.getClientCode(),
          request.getClientId(),
          request.getCameraName(),
          request.getCameraId(),
          request.getFireConfidence(),
          request.getSmokeConfidence(),
          request.getVlmDescription(),
          request.getVlmConfidence(),
          request.getDetectionTime(),
          null,
          request.getIsBeta() != null ? request.getIsBeta() : false);
      return ResponseEntity.ok("화재 감지 리치 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("화재 감지 리치 알림 전송 실패", e);
      return ResponseEntity.badRequest().body("화재 감지 리치 알림 전송 실패: " + e.getMessage());
    }
  }

  /**
   * 화재 감지 테스트용 엔드포인트 (샘플 데이터로 테스트)
   */
  @GetMapping("/fire-test")
  public ResponseEntity<String> testFireAlert() {
    try {
      slackService.sendFireDetectionRichAlert(
          "알체라 본사",
          "ALCHERA-HQ",
          "alchera-hq",
          "로비 카메라 #1",
          "client-123",
          0.85,
          0.72,
          "연기가 감지되었으며, 화재 가능성이 높음",
          0.91,
          LocalDateTime.now(),
          null,
          false);
      return ResponseEntity.ok("화재 감지 테스트 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("화재 감지 테스트 실패", e);
      return ResponseEntity.badRequest().body("화재 감지 테스트 실패: " + e.getMessage());
    }
  }
  
  /**
   * AI 모델 화재 감지 테스트용 엔드포인트
   */
  @GetMapping("/admin/slack/test/ai-event")
  public ResponseEntity<String> testAIFireAlert() {
    try {
      slackService.sendFireDetectionRichAlert(
          "테스트 고객사",
          "TEST-CLIENT",
          "test-client-123",
          "테스트 카메라 #1",
          "camera-456",
          0.85,
          0.72,
          "화재와 연기가 감지되었습니다",
          0.91,
          LocalDateTime.now(),
          "https://example.com/test-image.jpg",
          false,
          false); // AI 모델 이벤트
      return ResponseEntity.ok("AI 모델 화재 감지 테스트 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("AI 모델 화재 감지 테스트 실패", e);
      return ResponseEntity.badRequest().body("AI 모델 화재 감지 테스트 실패: " + e.getMessage());
    }
  }
  
  /**
   * HITL 화재 감지 테스트용 엔드포인트
   */
  @GetMapping("/admin/slack/test/hitl-event")
  public ResponseEntity<String> testHITLFireAlert() {
    try {
      slackService.sendFireDetectionRichAlert(
          "테스트 고객사",
          "TEST-CLIENT",
          "test-client-123",
          "테스트 카메라 #2",
          "camera-789",
          0.65,
          0.55,
          "사람이 검토한 결과 화재로 확정",
          0.75,
          LocalDateTime.now(),
          "https://example.com/test-image-hitl.jpg",
          false,
          true); // HITL 이벤트
      return ResponseEntity.ok("HITL 화재 감지 테스트 알림이 전송되었습니다.");
    } catch (Exception e) {
      log.error("HITL 화재 감지 테스트 실패", e);
      return ResponseEntity.badRequest().body("HITL 화재 감지 테스트 실패: " + e.getMessage());
    }
  }

  // DTO 클래스들
  public static class SlackMessageRequest {
    private String message;
    private Boolean isBeta = false;

    public String getMessage() {
      return message;
    }

    public void setMessage(String message) {
      this.message = message;
    }

    public Boolean getIsBeta() {
      return isBeta;
    }

    public void setIsBeta(Boolean isBeta) {
      this.isBeta = isBeta;
    }
  }

  public static class SlackRichMessageRequest {
    private String channel;
    private String title;
    private String message;
    private String color;
    private Boolean isBeta = false;

    public String getChannel() {
      return channel;
    }

    public void setChannel(String channel) {
      this.channel = channel;
    }

    public String getTitle() {
      return title;
    }

    public void setTitle(String title) {
      this.title = title;
    }

    public String getMessage() {
      return message;
    }

    public void setMessage(String message) {
      this.message = message;
    }

    public String getColor() {
      return color;
    }

    public void setColor(String color) {
      this.color = color;
    }

    public Boolean getIsBeta() {
      return isBeta;
    }

    public void setIsBeta(Boolean isBeta) {
      this.isBeta = isBeta;
    }
  }

  @Getter
  @Setter
  public static class FireDetectionRequest {
    private String clientName;
    private String clientCode;
    private String clientId;
    private String cameraName;
    private String cameraId;
    private String rtspUrl;
    private Double fireConfidence;
    private Double smokeConfidence;
    private String vlmDescription;
    private Double vlmConfidence;
    private LocalDateTime detectionTime;
    private Boolean isBeta = false; // 기본값 false
  }
}