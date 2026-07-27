package com.alchera.indoor_fire.database.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alchera.indoor_fire.database.entity.Session;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.types.PlatformType;

public interface SessionRepository extends JpaRepository<Session, UUID> {
  Session findByid(UUID id);

  Session findByUserAndPlatformType(User user, PlatformType platformType);

  Session findByJwtToken(String jwtToken);
}
