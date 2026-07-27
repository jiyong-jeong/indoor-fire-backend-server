package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Client;

@Repository
public interface ClientRepository extends JpaRepository<Client, UUID> {
  Client findByNameAndIsActiveIsTrue(String clientName);

  Client findByIdAndIsActiveIsTrue(UUID clientId);

  Client findByNameAndIsActiveIsTrueAndIsDeletedFalse(String clientName);

  Client findByIdAndIsActiveIsTrueAndIsDeletedFalse(UUID clientId);

  Long countByIsDeletedFalse();

  @Query("SELECT c, COUNT(DISTINCT u.id), COUNT(DISTINCT cam.id) FROM Client c LEFT JOIN User u ON u.client = c AND u.isDeleted = false LEFT JOIN Camera cam ON cam.device.client = c AND cam.isDeleted = false WHERE c.id = :clientId AND c.isDeleted = false GROUP BY c")
  Object findClientWithCount(@Param("clientId") UUID clientId);

  @Query("SELECT c, COUNT(DISTINCT u.id), COUNT(DISTINCT cam.id) FROM Client c LEFT JOIN User u ON u.client = c AND u.isDeleted = false LEFT JOIN Camera cam ON cam.device.client = c AND cam.isDeleted = false WHERE c.isActive = true AND c.isDeleted = false GROUP BY c ORDER BY c.createdAt DESC")
  Page<Object[]> findClientsWithCounts(Pageable pageable);

  Client findByAddressAndIsActiveIsTrue(String address);

  Client findByAddressAndIsActiveIsTrueAndIsDeletedFalse(String address);

  // ClientRepository에 추가
  @Query("SELECT c, COUNT(DISTINCT u.id), COUNT(DISTINCT cam.id) " +
      "FROM Client c " +
      "LEFT JOIN User u ON u.client = c AND u.isDeleted = false " +
      "LEFT JOIN Camera cam ON cam.device.client = c AND cam.isDeleted = false " +
      "WHERE c.isActive = true AND c.isDeleted = false AND c.description LIKE %:keyword% " +
      "GROUP BY c ORDER BY c.createdAt DESC")
  Page<Object[]> searchClientsByDescription(@Param("keyword") String keyword, Pageable pageable);

  @Query("SELECT c FROM Client c WHERE c.isActive = true AND c.isDeleted = false ORDER BY c.name ASC")
  List<Client> findAllActiveClients();

  // 성능 최적화를 위한 추가 옵션 - 전문 검색
  @Query(value = "SELECT c.*, COUNT(DISTINCT u.id) as user_count, COUNT(DISTINCT cam.id) as camera_count " +
      "FROM client c " +
      "LEFT JOIN users u ON u.client_id = c.id AND u.is_deleted = false " +
      "LEFT JOIN device d ON d.client_id = c.id AND d.is_deleted = false " +
      "LEFT JOIN camera cam ON cam.device_id = d.id AND cam.is_deleted = false " +
      "WHERE c.is_active = true AND c.is_deleted = false AND c.description ILIKE %:keyword% " +
      "GROUP BY c.id ORDER BY c.created_at DESC", nativeQuery = true)
  Page<Object[]> searchClientsByDescriptionNative(@Param("keyword") String keyword, Pageable pageable);
}
