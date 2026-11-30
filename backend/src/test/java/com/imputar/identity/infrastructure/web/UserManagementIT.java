/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

@AutoConfigureMockMvc
class UserManagementIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";

  private String adminBearer;

  @BeforeEach
  void setUp() throws Exception {
    activateAdmin(ADMIN_PASSWORD);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
  }

  @Test
  void shouldCreateAUserAndRequireActivation() throws Exception {
    createUser("910301", "nuevo910301@test.com", "USER")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.firstLogin").value(true))
        .andExpect(jsonPath("$.data.systemRole").value("USER"));

    awaitEmailTo("nuevo910301@test.com", "Bienvenido");
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("910301", "910301")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.activationRequired").value(true))
        .andExpect(jsonPath("$.data.token").doesNotExist());
  }

  @Test
  void shouldRejectDuplicatesInvalidEmployeeNumberAndBlankEmail() throws Exception {
    createUser("910302", "nuevo910302@test.com", "USER").andExpect(status().isOk());

    createUser("910302", "otro910302@test.com", "USER").andExpect(status().isBadRequest());
    createUser("910303", "nuevo910302@test.com", "USER").andExpect(status().isBadRequest());
    createUser("12345", "invalido@test.com", "USER").andExpect(status().isBadRequest());
    createUser("910304", "", "USER").andExpect(status().isBadRequest());
  }

  @Test
  void shouldUpdateFieldsAndFallbackInvalidRoleToUser() throws Exception {
    createUser("910305", "nuevo910305@test.com", "USER").andExpect(status().isOk());
    User user = userRepository.findByEmployeeNumber("910305").orElseThrow();

    mockMvc
        .perform(
            put("/api/users/" + user.getId())
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"firstName\":\"María\",\"lastName\":\"Pérez\",\"systemRole\":\"invalid-role\",\"active\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.firstName").value("María"))
        .andExpect(jsonPath("$.data.systemRole").value("USER"));
  }

  @Test
  void shouldReissueActivationWhenAdminChangesEmailOfPendingUser() throws Exception {
    createUser("910306", "viejo910306@test.com", "USER").andExpect(status().isOk());
    User user = userRepository.findByEmployeeNumber("910306").orElseThrow();

    mockMvc
        .perform(
            put("/api/users/" + user.getId())
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"corregido910306@test.com\"}"))
        .andExpect(status().isOk());

    awaitEmailTo("corregido910306@test.com", "Activación");
    assertThat(activationTokenOf(user)).isNotBlank();
  }

  @Test
  void shouldNotReissueActivationForActiveUsers() throws Exception {
    User user = createActiveUser("910307", "UserPass123", SystemRole.USER);

    mockMvc
        .perform(
            put("/api/users/" + user.getId())
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"corregido910307@test.com\"}"))
        .andExpect(status().isOk());

    assertThat(
            accountActivationTokenRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(
                user.getId()))
        .isEmpty();
  }

  @Test
  void shouldRejectBlankEmailOnUpdate() throws Exception {
    User user = createActiveUser("910308", "UserPass123", SystemRole.USER);

    mockMvc
        .perform(
            put("/api/users/" + user.getId())
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"   \"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldResetPasswordAndReturnToFirstLogin() throws Exception {
    User user = createActiveUser("910309", "UserPass123", SystemRole.USER);

    mockMvc
        .perform(
            post("/api/users/" + user.getId() + "/reset-password")
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk());

    assertThat(userRepository.findByEmployeeNumber("910309").orElseThrow().isFirstLogin()).isTrue();
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("910309", "910309")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.activationRequired").value(true));
  }

  @Test
  void shouldListUsersWithPaginationAndStats() throws Exception {
    mockMvc
        .perform(get("/api/users?size=5").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").isArray());
    mockMvc
        .perform(get("/api/users/all").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/users/stats").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalRegistered").isNumber());
    mockMvc
        .perform(get("/api/users/my-subordinates").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/users/has-subordinates").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(false));
  }

  @Test
  void shouldImportUsersFromCsvAndReportRowErrors() throws Exception {
    String csv =
        "employeeNumber,email,firstName,lastName,role\n"
            + "910310,csv910310@test.com,Ana,Perez,USER\n"
            + "BAD,csvbad@test.com,Bad,Row,USER\n";
    MockMultipartFile file = new MockMultipartFile("file", "users.csv", "text/csv", csv.getBytes());

    mockMvc
        .perform(
            multipart("/api/users/bulk-import")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.created").value(1))
        .andExpect(jsonPath("$.data.failed").value(1));
  }

  @Test
  void shouldPreventLoginOfDeactivatedUsers() throws Exception {
    User user = createActiveUser("910311", "UserPass123", SystemRole.USER);

    mockMvc
        .perform(
            put("/api/users/" + user.getId())
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("910311", "UserPass123")))
        .andExpect(status().isUnauthorized());
  }

  private org.springframework.test.web.servlet.ResultActions createUser(
      String employeeNumber, String email, String role) throws Exception {
    return mockMvc.perform(
        post("/api/users")
            .header(HttpHeaders.AUTHORIZATION, adminBearer)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"employeeNumber\":\""
                    + employeeNumber
                    + "\",\"email\":\""
                    + email
                    + "\",\"firstName\":\"Nombre\",\"lastName\":\"Apellido\",\"systemRole\":\""
                    + role
                    + "\"}"));
  }

  private String loginBody(String employeeNumber, String password) {
    return "{\"employeeNumber\":\"" + employeeNumber + "\",\"password\":\"" + password + "\"}";
  }
}
