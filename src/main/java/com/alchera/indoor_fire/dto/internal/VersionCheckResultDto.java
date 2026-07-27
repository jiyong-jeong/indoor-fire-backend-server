package com.alchera.indoor_fire.dto.internal;

import java.util.UUID;

import com.alchera.indoor_fire.database.types.ServiceTarget;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionCheckResultDto {
  private UUID deviceId;
  private String deviceName;
  private String clientName;
  private String clientCode;
  private ServiceTarget serviceTarget;
  private String currentVersion;
  private String latestVersion;
  private Boolean isOutdated;
}