package com.alchera.indoor_fire.database.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.UserEventCheckHistories;

@Repository
public interface UserEventCheckHistoriesRespository extends JpaRepository<UserEventCheckHistories, UUID> {
  UserEventCheckHistories[] findByUserId(UUID userId);

  UserEventCheckHistories[] findByEventId(UUID eventId);

  UserEventCheckHistories findByUserIdAndEventId(UUID userId, UUID eventId);
}
