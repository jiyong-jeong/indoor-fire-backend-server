package com.alchera.indoor_fire.database.repository;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.ApiHistories;

@Repository
public interface ApiHistoriesRepository extends JpaRepository<ApiHistories, UUID> {

  // select where bigger than oneDayAgo
  ApiHistories[] getApiHistoriesByStartTimeGreaterThan(LocalDateTime oneDayAgo);

  // select where bigger than oneDayAgo order by start_time
  ApiHistories[] getApiHistoriesByStartTimeGreaterThanOrderByStartTime(LocalDateTime oneDayAgo);
}
