/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.AccountActivationTokenRepository;
import com.imputar.identity.domain.repository.PasswordResetTokenRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.shared.infrastructure.security.JwtTokenProvider;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Tag("integration")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer("postgres:16-alpine")
          .withDatabaseName("imputar_test")
          .withUsername("test_user")
          .withPassword("test_pass")
          .withReuse(true);

  static final GenericContainer<?> MAILDEV =
      new GenericContainer<>(DockerImageName.parse("maildev/maildev:2.1.0"))
          .withExposedPorts(1025, 1080)
          .waitingFor(Wait.forHttp("/").forPort(1080).withStartupTimeout(Duration.ofSeconds(30)));

  static {
    POSTGRES.start();
    MAILDEV.start();
  }

  @Autowired protected MockMvc mockMvc;

  @Autowired protected ObjectMapper objectMapper;

  @Autowired protected UserRepository userRepository;

  @Autowired protected AccountActivationTokenRepository accountActivationTokenRepository;

  @Autowired protected PasswordResetTokenRepository passwordResetTokenRepository;

  @Autowired protected ProjectRepository projectRepository;

  @Autowired protected TimeEntryRepository timeEntryRepository;

  @Autowired protected JwtTokenProvider jwtTokenProvider;

  @Autowired protected PasswordEncoder passwordEncoder;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
    registry.add("spring.flyway.user", POSTGRES::getUsername);
    registry.add("spring.flyway.password", POSTGRES::getPassword);
    registry.add("spring.mail.host", MAILDEV::getHost);
    registry.add("spring.mail.port", () -> MAILDEV.getMappedPort(1025));
    registry.add(
        "app.jwt.secret", () -> "TEST_SECRET_TEST_SECRET_TEST_SECRET_TEST_SECRET_TEST_SECRET_");
    registry.add("app.jwt.expiration", () -> "86400000");
    registry.add("app.frontend.url", () -> "http://localhost:3000");
    registry.add("app.smtp.restrict-to-corporate-domain", () -> "false");
    registry.add("app.smtp.corporate-domain", () -> "");
    registry.add("app.activation.log-token", () -> "false");
    registry.add("app.activation.expiration-hours", () -> "72");
    registry.add("app.password-reset.expiration-hours", () -> "24");
  }

  @BeforeEach
  void clearMaildev() {
    maildevClient().delete().uri("/email/all").retrieve().toBodilessEntity();
  }

  protected RestClient maildevClient() {
    return RestClient.builder()
        .baseUrl("http://" + MAILDEV.getHost() + ":" + MAILDEV.getMappedPort(1080))
        .requestFactory(new SimpleClientHttpRequestFactory())
        .build();
  }

  protected JsonNode[] maildevMessages() {
    String body = maildevClient().get().uri("/email").retrieve().body(String.class);
    return objectMapper.readValue(body, JsonNode[].class);
  }

  protected void awaitEmailTo(String address, String subjectFragment) {
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() ->
            assertThat(maildevMessages())
                .anySatisfy(message -> {
                  assertThat(message.path("to").toString()).contains(address);
                  assertThat(message.path("subject").asString()).contains(subjectFragment);
                }));
  }

  protected void resetAdminToFirstLogin() {
    User admin = userRepository.findByEmployeeNumber("000001").orElseThrow();
    admin.changePassword(passwordEncoder.encode("000001"));
    admin.setFirstLogin(true);
    admin.setActive(true);
    admin.setSystemRole(SystemRole.ADMIN);
    admin.setEmail("admin@imputar.com");
    userRepository.save(admin);
    accountActivationTokenRepository.deleteByUserId(admin.getId());
  }

  protected void activateAdmin(String password) {
    User admin = userRepository.findByEmployeeNumber("000001").orElseThrow();
    admin.completeActivation(passwordEncoder.encode(password));
    admin.setActive(true);
    admin.setSystemRole(SystemRole.ADMIN);
    admin.setEmail("admin@imputar.com");
    userRepository.save(admin);
    accountActivationTokenRepository.deleteByUserId(admin.getId());
  }

  protected User createActiveUser(String employeeNumber, String password, SystemRole role) {
    User user =
        userRepository
            .findByEmployeeNumber(employeeNumber)
            .orElseGet(() ->
                new User(
                    employeeNumber,
                    employeeNumber + "@test.com",
                    passwordEncoder.encode(password),
                    "Test",
                    "User",
                    role));
    user.setActive(true);
    user.setSystemRole(role);
    user.completeActivation(passwordEncoder.encode(password));
    user = userRepository.save(user);
    accountActivationTokenRepository.deleteByUserId(user.getId());
    return user;
  }

  protected User createFirstLoginUser(String employeeNumber) {
    User user =
        userRepository
            .findByEmployeeNumber(employeeNumber)
            .orElseGet(() ->
                new User(
                    employeeNumber,
                    employeeNumber + "@test.com",
                    passwordEncoder.encode(employeeNumber),
                    "Test",
                    "User",
                    SystemRole.USER));
    user.changePassword(passwordEncoder.encode(employeeNumber));
    user.setFirstLogin(true);
    user.setActive(true);
    user.setSystemRole(SystemRole.USER);
    user.setEmail(employeeNumber + "@test.com");
    user = userRepository.save(user);
    accountActivationTokenRepository.deleteByUserId(user.getId());
    return user;
  }

  protected Project createProject(String code, String name) {
    return projectRepository
        .findByCode(code)
        .orElseGet(() -> projectRepository.save(new Project(code, name, "Integration test")));
  }

  protected TimeEntry createTimeEntry(
      User user, Project project, LocalDate entryDate, BigDecimal hours) {
    return timeEntryRepository.save(
        TimeEntry.builder()
            .userId(user.getId())
            .projectId(project.getId())
            .entryDate(entryDate)
            .hours(hours)
            .status(TimeEntryStatus.PENDING)
            .build());
  }

  protected String jwtForFirstLogin(User user) {
    return jwtTokenProvider.generateToken(
        user.getId(), user.getEmployeeNumber(), user.getSystemRole().name());
  }

  protected String activationTokenOf(User user) {
    return accountActivationTokenRepository
        .findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(user.getId())
        .orElseThrow()
        .getToken();
  }

  protected String bearer(String employeeNumber, String password) throws Exception {
    String token = login(employeeNumber, password);
    assertThat(token).isNotBlank();
    return "Bearer " + token;
  }

  protected String login(String employeeNumber, String password) throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber(employeeNumber);
    request.setPassword(password);

    String response =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andReturn()
            .getResponse()
            .getContentAsString();

    return objectMapper.readTree(response).path("data").path("token").asString();
  }
}
