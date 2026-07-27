package com.alchera.indoor_fire.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.monitoring.DisconnectedCameraNotificationService;

import lombok.extern.slf4j.Slf4j;

/**
 * 연결 끊긴 카메라 알림 스케줄러
 * application.properties에서 scheduler.disconnected-camera.enabled=true로 설정시 활성화
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "scheduler.disconnected-camera.enabled", havingValue = "true")
public class DisconnectedCameraScheduler {

  private final DisconnectedCameraNotificationService notificationService;

  public DisconnectedCameraScheduler(DisconnectedCameraNotificationService notificationService) {
    this.notificationService = notificationService;
  }

  /**
   * 매일 오전 9시에 어제의 연결 끊긴 카메라 리포트 전송
   * cron = "초 분 시 일 월 요일"
   */
  @Scheduled(cron = "${scheduler.disconnected-camera.cron:0 0 9 * * ?}")
  public void sendDailyDisconnectedCameraReport() {
    log.info("Starting scheduled disconnected camera report");
    try {
      // 어제 하루 동안의 데이터를 집계하여 전송
      notificationService.sendYesterdayDisconnectedCameraNotification();
      log.info("Scheduled disconnected camera report completed successfully");
    } catch (Exception e) {
      log.error("Failed to send scheduled disconnected camera report", e);
    }
  }

  /**
   * 실시간 모니터링용 - 10분마다 최신 모니터링 데이터 기준으로 체크
   * 각 디바이스의 마지막 모니터링 데이터를 확인하여 연결 끊긴 카메라 알람
   * 
   * 2026-02-20: 실시간 알람 비활성화
   */
  // @Scheduled(cron = "${scheduler.disconnected-camera.realtime.cron:0 */10 * * * ?}")
  public void checkRealtimeDisconnectedCameras() {
    log.debug("Starting realtime disconnected camera check based on latest monitoring");
    try {
      // 각 디바이스의 최신 모니터링 데이터 기준으로 연결 끊긴 카메라 확인
      notificationService.sendRealtimeDisconnectedCameraNotification();
      log.debug("Realtime disconnected camera check completed");
    } catch (Exception e) {
      log.error("Failed to execute realtime disconnected camera check", e);
    }
  }
}