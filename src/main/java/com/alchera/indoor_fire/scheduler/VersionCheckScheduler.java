package com.alchera.indoor_fire.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.service.version.VersionCheckService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.version-check.enabled", havingValue = "true", matchIfMissing = true)
public class VersionCheckScheduler {

  private final VersionCheckService versionCheckService;

  /**
   * Check for outdated versions daily at 9:00 AM
   */
  @Scheduled(cron = "${scheduler.version-check.cron:0 0 9 * * ?}")
  public void checkOutdatedVersions() {
    log.info("Starting scheduled version check");
    
    try {
      versionCheckService.checkAndNotifyOutdatedVersions();
      log.info("Scheduled version check completed successfully");
    } catch (Exception e) {
      log.error("Error during scheduled version check: {}", e.getMessage(), e);
    }
  }
}