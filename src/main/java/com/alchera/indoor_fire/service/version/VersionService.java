package com.alchera.indoor_fire.service.version;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alchera.indoor_fire.database.entity.Version;
import com.alchera.indoor_fire.database.repository.VersionRepository;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VersionService {

  private final VersionRepository versionRepository;

  /**
   * Create a new version
   */
  @Transactional
  public Version createVersion(String versionString, ServiceTarget serviceTarget,
      Float fireThreshold, Float smokeThreshold,
      Float personThreshold, Float plateThreshold) throws FireScoutError {
    
    // Check if version already exists for this service target
    if (versionRepository.existsByVersionAndServiceTarget(versionString, serviceTarget)) {
      log.error("Version {} already exists for service target {}", versionString, serviceTarget);
      throw new FireScoutError(BaseResponseEnumCode.CODE_06); // Already exists
    }
    
    Version version = new Version();
    version.setVersion(versionString);
    version.setServiceTarget(serviceTarget);
    version.setFireThreshold(fireThreshold);
    version.setSmokeThreshold(smokeThreshold);
    version.setPersonThreshold(personThreshold);
    version.setPlateThreshold(plateThreshold);
    
    Version savedVersion = versionRepository.save(version);
    log.info("Created new version: {} for service target: {}", versionString, serviceTarget);
    
    return savedVersion;
  }

  /**
   * Update an existing version
   */
  @Transactional
  public Version updateVersion(UUID id, String versionString, ServiceTarget serviceTarget,
      Float fireThreshold, Float smokeThreshold,
      Float personThreshold, Float plateThreshold) throws FireScoutError {
    
    Version version = versionRepository.findById(id)
        .orElseThrow(() -> new FireScoutError(BaseResponseEnumCode.CODE_07)); // Not found
    
    // Check if new version string conflicts with existing one
    if (versionString != null && !versionString.equals(version.getVersion())) {
      ServiceTarget targetToCheck = serviceTarget != null ? serviceTarget : version.getServiceTarget();
      if (versionRepository.existsByVersionAndServiceTarget(versionString, targetToCheck)) {
        log.error("Version {} already exists for service target {}", versionString, targetToCheck);
        throw new FireScoutError(BaseResponseEnumCode.CODE_06); // Already exists
      }
      version.setVersion(versionString);
    }
    
    if (serviceTarget != null) {
      version.setServiceTarget(serviceTarget);
    }
    if (fireThreshold != null) {
      version.setFireThreshold(fireThreshold);
    }
    if (smokeThreshold != null) {
      version.setSmokeThreshold(smokeThreshold);
    }
    if (personThreshold != null) {
      version.setPersonThreshold(personThreshold);
    }
    if (plateThreshold != null) {
      version.setPlateThreshold(plateThreshold);
    }
    
    Version updatedVersion = versionRepository.save(version);
    log.info("Updated version: {} for service target: {}", updatedVersion.getVersion(), updatedVersion.getServiceTarget());
    
    return updatedVersion;
  }

  /**
   * Get version by ID
   */
  public Version getVersionById(UUID id) throws FireScoutError {
    return versionRepository.findById(id)
        .orElseThrow(() -> new FireScoutError(BaseResponseEnumCode.CODE_07)); // Not found
  }

  /**
   * Get all versions with pagination
   */
  public Page<Version> getAllVersions(int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
    return versionRepository.findAll(pageable);
  }

  /**
   * Get versions by service target
   */
  public Page<Version> getVersionsByServiceTarget(ServiceTarget serviceTarget, int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
    return versionRepository.findByServiceTarget(serviceTarget, pageable);
  }

  /**
   * Get latest version by service target
   */
  public Version getLatestVersionByServiceTarget(ServiceTarget serviceTarget) throws FireScoutError {
    return versionRepository.findLatestByServiceTarget(serviceTarget)
        .orElseThrow(() -> new FireScoutError(BaseResponseEnumCode.CODE_07)); // Not found
  }

  /**
   * Delete version by ID
   */
  @Transactional
  public void deleteVersion(UUID id) throws FireScoutError {
    Version version = versionRepository.findById(id)
        .orElseThrow(() -> new FireScoutError(BaseResponseEnumCode.CODE_07)); // Not found
    
    versionRepository.delete(version);
    log.info("Deleted version: {} for service target: {}", version.getVersion(), version.getServiceTarget());
  }

  /**
   * Check if version exists
   */
  public boolean versionExists(String versionString, ServiceTarget serviceTarget) {
    return versionRepository.existsByVersionAndServiceTarget(versionString, serviceTarget);
  }
}