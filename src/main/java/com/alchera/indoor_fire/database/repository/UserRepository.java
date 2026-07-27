package com.alchera.indoor_fire.database.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
  User findByLoginId(String loginId);

  User findByLoginIdAndIsActiveTrue(String loginId);

  User findByIdAndIsActiveTrue(UUID id);

  List<User> findByClient(Client client);

  List<User> findByClientAndIsActiveTrue(Client client);

  Page<User> findByClientAndIsActiveTrue(Client client, Pageable pageable);

  // order by createdAt asc
  Page<User> findByClientAndIsActiveTrueOrderByCreatedAtAsc(Client client, Pageable pageable);

  // order by createdAt desc
  // Page<User> findByClientAndIsActiveTrueOrderByCreatedAtDesc(Client client,
  // Pageable pageable);

  // order by createdAt desc
  Page<User> findByClientOrderByCreatedAtDesc(Client client, Pageable pageable);

  // Methods with isDeleted filtering
  User findByIdAndIsDeletedFalse(UUID id);

  User findByIdAndIsActiveTrueAndIsDeletedFalse(UUID id);

  User findByLoginIdAndIsDeletedFalse(String loginId);

  User findByLoginIdAndIsActiveTrueAndIsDeletedFalse(String loginId);

  List<User> findByClientAndIsDeletedFalse(Client client);

  List<User> findByClientAndIsActiveTrueAndIsDeletedFalse(Client client);

  Page<User> findByClientAndIsDeletedFalseOrderByCreatedAtDesc(Client client, Pageable pageable);

}
