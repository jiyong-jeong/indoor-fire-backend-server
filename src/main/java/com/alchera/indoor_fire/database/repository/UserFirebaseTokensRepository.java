package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.UserFirebaseTokens;
import com.alchera.indoor_fire.database.types.DeviceType;

@Repository
public interface UserFirebaseTokensRepository extends JpaRepository<UserFirebaseTokens, UUID> {
  List<UserFirebaseTokens> findByUserId(UUID userId);

  UserFirebaseTokens findByToken(String token);

  UserFirebaseTokens findByUserIdAndToken(UUID userId, String token);

  UserFirebaseTokens findByDeviceTypeAndUserId(DeviceType deviceType, UUID userId);
}
