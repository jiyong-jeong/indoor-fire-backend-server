package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Version;
import com.alchera.indoor_fire.database.types.ServiceTarget;

@Repository
public interface VersionRepository extends JpaRepository<Version, UUID> {
  
  // Find by version string
  Optional<Version> findByVersion(String version);
  
  // Find by service target
  List<Version> findByServiceTarget(ServiceTarget serviceTarget);
  
  // Find by service target with pagination
  Page<Version> findByServiceTarget(ServiceTarget serviceTarget, Pageable pageable);
  
  // Find by version and service target
  Optional<Version> findByVersionAndServiceTarget(String version, ServiceTarget serviceTarget);
  
  // Find all ordered by created date
  @Query("SELECT v FROM Version v ORDER BY v.createdAt DESC")
  Page<Version> findAllOrderByCreatedAtDesc(Pageable pageable);
  
  // Find latest version by service target
  @Query("SELECT v FROM Version v WHERE v.serviceTarget = :serviceTarget ORDER BY v.createdAt DESC LIMIT 1")
  Optional<Version> findLatestByServiceTarget(@Param("serviceTarget") ServiceTarget serviceTarget);
  
  // Check if version exists for service target
  boolean existsByVersionAndServiceTarget(String version, ServiceTarget serviceTarget);
}