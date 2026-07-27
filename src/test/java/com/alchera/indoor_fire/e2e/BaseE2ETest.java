package com.alchera.indoor_fire.e2e;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.repository.WeeklyReportHistoryRecipientRepository;
import com.alchera.indoor_fire.database.repository.WeeklyReportHistoryRepository;
import com.alchera.indoor_fire.database.types.ConnectionStatus;
import com.alchera.indoor_fire.database.types.UserRole;
import com.alchera.indoor_fire.service.mail.EmailService;
import com.alchera.indoor_fire.util.jwt.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("e2e")
public abstract class BaseE2ETest {

  @DynamicPropertySource
  static void registerDataSourceProperties(DynamicPropertyRegistry registry) {
    PostgresTestContainer.registerProperties(registry);
  }

  @Autowired protected WebApplicationContext webApplicationContext;
  @Autowired protected ObjectMapper objectMapper;
  @Autowired protected JwtUtil jwtUtil;
  @Autowired protected ClientRepository clientRepository;
  @Autowired protected UserRepository userRepository;
  @Autowired protected DeviceRepository deviceRepository;
  @Autowired protected JdbcTemplate jdbcTemplate;
  @Autowired protected WeeklyReportHistoryRepository historyRepository;
  @Autowired protected WeeklyReportHistoryRecipientRepository recipientRepository;

  @MockBean protected EmailService emailService;

  protected MockMvc mockMvc;

  @BeforeEach
  void setUpMockMvc() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
  }

  @BeforeEach
  void resetTestData() {
    jdbcTemplate.execute(
        "TRUNCATE TABLE weekly_report_history_recipient, weekly_report_history RESTART IDENTITY CASCADE");
    jdbcTemplate.update("DELETE FROM device WHERE name LIKE 'e2e-%'");
    jdbcTemplate.update("DELETE FROM users WHERE login_id LIKE 'e2e-%'");
    jdbcTemplate.update("DELETE FROM client WHERE name LIKE 'e2e-%'");
  }

  protected Client createClient(String suffix) {
    Client client = new Client();
    String name = "e2e-" + suffix + "-" + UUID.randomUUID().toString().substring(0, 8);
    client.setName(name);
    client.setDescription(name);
    client.setAddress(name + "-addr-" + UUID.randomUUID());
    client.setIsActive(true);
    client.setEventImage(true);
    client.setIsCommissioningMode(false);
    client.setIsDemoMode(false);
    client.setIsFireAlertEnabled(true);
    client.setIsDeleted(false);
    client.setCreatedAt(LocalDateTime.now());
    client.setUpdatedAt(LocalDateTime.now());
    return clientRepository.save(client);
  }

  protected User createUser(Client client, String email) {
    User user = new User();
    user.setClient(client);
    user.setName("e2e-user-" + UUID.randomUUID().toString().substring(0, 6));
    user.setDescription("e2e test user");
    user.setEmail(email);
    user.setPhone("000-0000-0000");
    user.setRole(UserRole.USER);
    user.setLoginId("e2e-" + UUID.randomUUID().toString().substring(0, 8));
    user.setPassword("e2e-password");
    user.setSalt("e2e-salt");
    user.setActive(true);
    user.setIsDeleted(false);
    user.setCreatedAt(LocalDateTime.now());
    user.setUpdatedAt(LocalDateTime.now());
    return userRepository.save(user);
  }

  protected Device createDevice(Client client, String prometheusJob) {
    Device device = new Device();
    String name = "e2e-device-" + UUID.randomUUID().toString().substring(0, 8);
    device.setClient(client);
    device.setName(name);
    device.setDescription(name);
    device.setPrometheusJob(prometheusJob);
    device.setIsActive(true);
    device.setIsVlmBypass(false);
    device.setIsCapturedImageUpload(false);
    device.setIsInferenceBypass(false);
    device.setIsAnonymizationBypass(false);
    device.setFireThreshold(0.5f);
    device.setSmokeThreshold(0.5f);
    device.setPersonThreshold(0.5f);
    device.setPlateThreshold(0.5f);
    device.setImageCaptureInterval(1);
    device.setIsDeleted(false);
    device.setConnectionStatus(ConnectionStatus.UNKNOWN);
    device.setCreatedAt(LocalDateTime.now());
    device.setUpdatedAt(LocalDateTime.now());
    return deviceRepository.save(device);
  }

  protected String tokenFor(User user) {
    return jwtUtil.generateRefreshToken(user);
  }

  /**
   * Returns a valid token whose claims map to the seeded admin client + an e2e admin user.
   * The admin client is seeded by the init Flyway migration; we attach a fresh e2e admin user.
   */
  protected String adminToken() {
    Client admin = clientRepository.findByNameAndIsActiveIsTrueAndIsDeletedFalse("admin");
    if (admin == null) {
      throw new IllegalStateException("Admin client not seeded — Flyway init migration missing?");
    }
    User adminUser = createUser(admin, "e2e-admin@test.com");
    adminUser.setRole(UserRole.ADMIN);
    userRepository.save(adminUser);
    return tokenFor(adminUser);
  }

  protected String bearer(String token) {
    return "Bearer " + token;
  }
}
