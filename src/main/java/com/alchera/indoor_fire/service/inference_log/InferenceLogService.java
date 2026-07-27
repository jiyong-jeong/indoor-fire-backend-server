package com.alchera.indoor_fire.service.inference_log;

import java.util.List;
import java.util.UUID;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.database.repository.InferenceLogRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class InferenceLogService {

  private final InferenceLogRepository inferenceLogRepository;

  public InferenceLogService(
      InferenceLogRepository inferenceLogRepository) {
    this.inferenceLogRepository = inferenceLogRepository;
  }

  public InferenceLog saveInferenceLog(InferenceLog inferenceLog) {
    try {
      return inferenceLogRepository.save(inferenceLog);
    } catch (Exception e) {
      log.error("Failed to save inference log: {}", e.getMessage());
      throw new RuntimeException("Failed to save inference log", e);
    }
  }

  @Async
  public void saveAllWithEventId(List<InferenceLog> inferenceLogs, String eventId) {
    try {
      inferenceLogs.forEach(log -> log.setEventId(eventId));
      inferenceLogRepository.saveAll(inferenceLogs);
      log.info("[HITL_ASYNC] Saved {} inference logs for eventId={}", inferenceLogs.size(), eventId);
    } catch (Exception e) {
      log.error("[HITL_ASYNC] Failed to save inference logs for eventId={}: {}", eventId, e.getMessage());
    }
  }

  public InferenceLog getInferenceLogById(UUID id) {
    return inferenceLogRepository.findById(id)
        .orElse(null);
  }

  public List<InferenceLog> getInferenceLogsByHitlId(String hitlId) {
    return inferenceLogRepository.findByHitlId(hitlId);
  }

}
