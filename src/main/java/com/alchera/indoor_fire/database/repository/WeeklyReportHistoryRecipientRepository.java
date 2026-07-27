package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.WeeklyReportHistoryRecipient;

@Repository
public interface WeeklyReportHistoryRecipientRepository
    extends JpaRepository<WeeklyReportHistoryRecipient, UUID> {

  List<WeeklyReportHistoryRecipient> findByHistoryId(UUID historyId);

  List<WeeklyReportHistoryRecipient> findByUserId(UUID userId);

  List<WeeklyReportHistoryRecipient> findByEmail(String email);
}
