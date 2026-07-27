package com.alchera.indoor_fire.service.apihistories;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.ApiHistories;
import com.alchera.indoor_fire.database.repository.ApiHistoriesRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class ApiHistoriesService {

  private final ApiHistoriesRepository apiHistoriesRepository;

  public ApiHistoriesService(ApiHistoriesRepository apiHistoriesRepository) {
    this.apiHistoriesRepository = apiHistoriesRepository;
  }

  @SuppressWarnings("null")
  public ApiHistories updateApiHistories(ApiHistories apiHistories) {
    Optional<ApiHistories> optionalApiHistories = apiHistoriesRepository.findById(apiHistories.getId());

    if (optionalApiHistories.isPresent()) {
      ApiHistories updateApiHistories = optionalApiHistories.get();
      updateApiHistories.setApiName(
          updateApiHistories.getApiName() == null ? apiHistories.getApiName() : updateApiHistories.getApiName());
      updateApiHistories.setStartTime(
          updateApiHistories.getStartTime() == null ? apiHistories.getStartTime() : updateApiHistories.getStartTime());
      updateApiHistories.setEndTime(
          updateApiHistories.getEndTime() == null ? apiHistories.getEndTime() : updateApiHistories.getEndTime());
      updateApiHistories.setStatus(
          updateApiHistories.getStatus() == null ? apiHistories.getStatus() : updateApiHistories.getStatus());
      updateApiHistories.setClientId(
          updateApiHistories.getClientId() == null ? apiHistories.getClientId()
              : updateApiHistories.getClientId());
      updateApiHistories.setDeviceId(
          updateApiHistories.getDeviceId() == null ? apiHistories.getDeviceId()
              : updateApiHistories.getDeviceId());

      String errorMessage = apiHistories.getErrorMessage();
      if (errorMessage != null && errorMessage.length() > 255) {
        errorMessage = errorMessage.substring(0, 255);
      }

      updateApiHistories.setErrorMessage(errorMessage);
      log.info("errorMessage: " + errorMessage);
      log.info("errorMessage length: " + errorMessage.length());
      return apiHistoriesRepository.saveAndFlush(updateApiHistories);
    } else {
      return apiHistoriesRepository.save(apiHistories);
    }
  }

  public ApiHistories saveApiHistories(ApiHistories apiHistories) {
    return apiHistoriesRepository.save(apiHistories);
  }

  public ApiHistories findById(UUID id) {
    return apiHistoriesRepository.findById(id).orElse(null);
  }

  public void deleteApiHistories(UUID id) {
    apiHistoriesRepository.deleteById(id);
  }

  public void deleteAllApiHistories() {
    apiHistoriesRepository.deleteAll();
  }

  public ApiHistories[] getApiHistoriesByStartTimeGreaterThanOrderByStartTime(LocalDateTime startTime) {
    return apiHistoriesRepository.getApiHistoriesByStartTimeGreaterThanOrderByStartTime(startTime);
  }
}
