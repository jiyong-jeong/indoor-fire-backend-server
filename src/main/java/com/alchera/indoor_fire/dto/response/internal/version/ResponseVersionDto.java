package com.alchera.indoor_fire.dto.response.internal.version;

import java.time.LocalDateTime;
import java.util.UUID;

import com.alchera.indoor_fire.database.entity.Version;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.dto.response.common.BaseResponse;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseVersionDto extends BaseResponse {
  private UUID id;
  private String version;
  private ServiceTarget serviceTarget;
  private LocalDateTime createdAt;
  private Float fireThreshold;
  private Float smokeThreshold;
  private Float personThreshold;
  private Float plateThreshold;
  
  public ResponseVersionDto() {
    super();
  }
  
  public ResponseVersionDto(Version version) {
    super();
    this.id = version.getId();
    this.version = version.getVersion();
    this.serviceTarget = version.getServiceTarget();
    this.createdAt = version.getCreatedAt();
    this.fireThreshold = version.getFireThreshold();
    this.smokeThreshold = version.getSmokeThreshold();
    this.personThreshold = version.getPersonThreshold();
    this.plateThreshold = version.getPlateThreshold();
  }
}