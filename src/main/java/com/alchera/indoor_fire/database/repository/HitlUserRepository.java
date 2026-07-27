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

import com.alchera.indoor_fire.database.entity.HitlUser;
import com.alchera.indoor_fire.database.types.HitlUserRole;

@Repository
public interface HitlUserRepository extends JpaRepository<HitlUser, UUID> {

  Optional<HitlUser> findByLoginId(String loginId);

  Optional<HitlUser> findByEmail(String email);

  List<HitlUser> findByRole(HitlUserRole role);

  List<HitlUser> findByIsActive(boolean isActive);

  List<HitlUser> findByIsDeleted(boolean isDeleted);

  Page<HitlUser> findByRole(HitlUserRole role, Pageable pageable);

  Page<HitlUser> findByIsActive(boolean isActive, Pageable pageable);

  @Query("SELECT u FROM HitlUser u WHERE u.isDeleted = false")
  List<HitlUser> findAllNotDeleted();

  @Query("SELECT u FROM HitlUser u WHERE u.isDeleted = false")
  Page<HitlUser> findAllNotDeleted(Pageable pageable);

  @Query("SELECT u FROM HitlUser u WHERE u.isActive = true AND u.isDeleted = false")
  List<HitlUser> findAllActiveNotDeleted();

  @Query("SELECT u FROM HitlUser u WHERE u.name LIKE %:keyword% OR u.email LIKE %:keyword% OR u.loginId LIKE %:keyword%")
  Page<HitlUser> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);

  @Query("SELECT COUNT(u) FROM HitlUser u WHERE u.role = :role AND u.isDeleted = false")
  Long countByRoleNotDeleted(@Param("role") HitlUserRole role);

  @Query("SELECT COUNT(u) FROM HitlUser u WHERE u.isActive = true AND u.isDeleted = false")
  Long countActiveUsers();

  boolean existsByLoginId(String loginId);

  boolean existsByEmail(String email);

  @Query("SELECT u FROM HitlUser u WHERE u.tempPassword IS NOT NULL AND u.isDeleted = false")
  List<HitlUser> findUsersWithTempPassword();
}