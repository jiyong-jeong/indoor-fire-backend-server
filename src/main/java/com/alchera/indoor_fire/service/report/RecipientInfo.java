package com.alchera.indoor_fire.service.report;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RecipientInfo {
  private final UUID userId;
  private final String email;

  public static RecipientInfo of(UUID userId, String email) {
    return new RecipientInfo(userId, email);
  }
}
