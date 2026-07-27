package com.alchera.indoor_fire.service.user;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.repository.ClientRepository;

import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.UserRole;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseDeleteAdminUserListDto;
import com.alchera.indoor_fire.util.password.PasswordGenerator;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UserService {

  private final UserRepository userRepository;

  private final ClientRepository clientRepository;

  public UserService(
      UserRepository userRepository,
      ClientRepository clientRepository) {
    this.userRepository = userRepository;
    this.clientRepository = clientRepository;

  }

  public User validateUser(
      String clientName,
      String loginId,
      String password) throws FireScoutError {

    Client client = clientRepository.findByNameAndIsActiveIsTrue(clientName);

    if (client == null) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);
    }

    UUID clientId = client.getId();
    log.info("clientId: {}", clientId);
    User user = userRepository.findByLoginIdAndIsActiveTrueAndIsDeletedFalse(loginId);

    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);

    UUID userClient = user.getClient().getId();
    log.info("userClientId: {}", userClient);
    if (!clientId.equals(userClient))
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);

    String hashedPassword = getHashedPassword(password, user.getSalt());
    log.info("hashedPassword: {}", hashedPassword);
    log.info("user.getPassword(): {}", user.getPassword());

    if (!hashedPassword.equals(user.getPassword()))
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);

    return user;
  }

  public String getHashedPassword(String password, String salt) {
    String saltedPassword = password + salt;
    return Base64.getEncoder().encodeToString(saltedPassword.getBytes());
  }

  private SecureRandom secureRandom = new SecureRandom();

  public String generateSalt() {
    byte[] salt = new byte[16];
    secureRandom.nextBytes(salt);
    return Base64.getEncoder().encodeToString(salt);
  }

  public User createUser(
      UUID clientId,
      String loginId,
      String name,
      String email,
      String phone,
      UserRole role,
      String description,
      Boolean isActive) throws FireScoutError {

    Client client = clientRepository.findById(clientId).get();

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    String password = PasswordGenerator.generateTempPassword();
    String salt = generateSalt();
    String hashedPassword = getHashedPassword(password, salt);

    User user = new User();

    LocalDateTime now = LocalDateTime.now();

    user.setClient(client);
    user.setLoginId(loginId);
    user.setPassword(hashedPassword);
    user.setSalt(salt);
    user.setName(name);
    user.setEmail(email);
    user.setPhone(phone);
    user.setRole(role);
    user.setDescription(description);
    user.setCreatedAt(now);
    user.setUpdatedAt(now);
    user.setActive(isActive == null ? true : isActive);

    userRepository.save(user);

    return user;
  }

  public User updateUser(
      UUID userId,
      String name,
      String email,
      String phone,
      UserRole role,
      String description,
      Boolean isActive) throws FireScoutError {

    User user = userRepository.findById(userId).orElse(null);

    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    if (name != null)
      user.setName(name);

    if (email != null)
      user.setEmail(email);

    if (phone != null)
      user.setPhone(phone);

    if (role != null)
      user.setRole(role);

    if (description != null)
      user.setDescription(description);

    if (isActive != null)
      user.setActive(isActive);

    LocalDateTime now = LocalDateTime.now();
    user.setUpdatedAt(now);

    return userRepository.save(user);
  }

  public List<User> getUsers(UUID clientId) throws FireScoutError {
    Client client = clientRepository.findById(clientId).get();

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return userRepository.findByClientAndIsDeletedFalse(client);
  }

  public Page<User> getUsers(UUID clientId, Integer page, Integer size) throws FireScoutError {
    Client client = clientRepository.findById(clientId).orElse(null);

    if (client == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return userRepository.findByClientAndIsDeletedFalseOrderByCreatedAtDesc(client, PageRequest.of(page, size));
  }

  public User deleteUser(UUID userId) throws FireScoutError {
    User user = userRepository.findByIdAndIsDeletedFalse(userId);

    log.warn("deleteUser user: {}", user);
    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    LocalDateTime now = LocalDateTime.now();
    String timestamp = now.toString().replace(":", "-").replace(".", "-");
    
    // Store original values for logging
    String originalLoginId = user.getLoginId();
    String originalName = user.getName();
    
    // Rename loginId and name to avoid conflicts with future users
    user.setLoginId(originalLoginId + "_deleted_" + timestamp);
    user.setName(originalName + "_deleted_" + timestamp);
    user.setIsDeleted(true);
    user.setActive(false);
    user.setDeletedAt(now);
    user.setUpdatedAt(now);
    
    log.info("User deleted - Original loginId: {}, Original name: {}, New loginId: {}, New name: {}", 
             originalLoginId, originalName, user.getLoginId(), user.getName());

    return userRepository.save(user);
  }

  @Transactional
  public ResponseDeleteAdminUserListDto deleteUsers(
      List<UUID> userIds) throws FireScoutError {

    List<UUID> deletedUserIds = new ArrayList<>();
    List<UUID> failedUserIds = new ArrayList<>();

    if (userIds == null || userIds.isEmpty())
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    for (UUID userId : userIds) {
      try {
        User deletedUser = deleteUser(userId);
        if (deletedUser != null) {
          deletedUserIds.add(deletedUser.getId());
          log.info("Successfully deleted user with ID: {}", userId);
        } else {
          log.warn("User with ID {} not found or already inactive", userId);
          failedUserIds.add(userId);
        }
      } catch (FireScoutError e) {
        log.error("Error deleting user with ID {}: {}", userId, e.getMessage());
        failedUserIds.add(userId);
      } catch (Exception e) {
        log.error("Error deleting user with ID {}: {}", userId, e.getMessage());
        failedUserIds.add(userId);
      }
    }

    return new ResponseDeleteAdminUserListDto(deletedUserIds, failedUserIds);
  }

  public User getUser(UUID userId) throws FireScoutError {
    User user = userRepository.findByIdAndIsDeletedFalse(userId);

    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    return user;
  }

  public Boolean checkUser(String loginId) throws FireScoutError {
    User user = userRepository.findByLoginIdAndIsDeletedFalse(loginId);

    if (user == null)
      return false;

    return true;
  }

  public Boolean updateUserPassword(
      UUID userId,
      String currentPassword,
      String newPassword) throws FireScoutError {

    User user = userRepository.findById(userId).orElse(null);

    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    String hashedCurrentPassword = getHashedPassword(currentPassword, user.getSalt());

    if (!hashedCurrentPassword.equals(user.getPassword()))
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);

    String salt = generateSalt();
    String hashedNewPassword = getHashedPassword(newPassword, salt);

    user.setPassword(hashedNewPassword);
    user.setSalt(salt);
    user.setTempPassword(null);

    LocalDateTime now = LocalDateTime.now();
    user.setUpdatedAt(now);

    userRepository.save(user);

    return true;
  }

  public User updateUserTempPassword(
      UUID userId,
      String tempPassword) throws FireScoutError {

    User user = userRepository.findById(userId).orElse(null);

    if (user == null)
      throw new FireScoutError(BaseResponseEnumCode.CODE_07);

    String salt = generateSalt();
    String hashedTempPassword = getHashedPassword(tempPassword, salt);

    user.setTempPassword(hashedTempPassword);
    user.setPassword(hashedTempPassword);
    user.setSalt(salt);

    LocalDateTime now = LocalDateTime.now();
    user.setUpdatedAt(now);

    User updatedUser = userRepository.save(user);

    return updatedUser;
  }
}
