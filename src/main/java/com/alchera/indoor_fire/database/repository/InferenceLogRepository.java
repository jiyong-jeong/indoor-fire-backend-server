package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.InferenceLog;

@Repository
public interface InferenceLogRepository extends JpaRepository<InferenceLog, UUID> {
  
  List<InferenceLog> findByHitlId(String hitlId);
}
