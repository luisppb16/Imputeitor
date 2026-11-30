/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.application.dto.ActivateAccountRequest;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.identity.domain.model.User;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class AuthIT extends AbstractIntegrationTest {

  private static final String ADMIN_EMPLOYEE_NUMBER = "000001";
  private static final String INITIAL_PASSWORD = "000001";
  private static final String NEW_PASSWORD = "NuevaPass123";

  @BeforeEach
  void setUp() {
    resetAdminToFirstLogin();
  }

  @Test
  void shouldRequireActivationInsteadOfReturningJwtOnFirstLogin() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber(ADMIN_EMPLOYEE_NUMBER);
    request.setPassword(INITIAL_PASSWORD);

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.activationRequired").value(true))
        .andExpect(jsonPath("$.data.token").doesNotExist())
        .andExpect(jsonPath("$.data.user.employeeNumber").value(ADMIN_EMPLOYEE_NUMBER))
        .andExpect(jsonPath("$.data.user.systemRole").value("ADMIN"));
  }

  @Test
  void shouldActivateAccountAndLoginWithNewPassword() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber(ADMIN_EMPLOYEE_NUMBER);
    request.setPassword(INITIAL_PASSWORD);

    mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)));

    User admin = userRepository.findByEmployeeNumber(ADMIN_EMPLOYEE_NUMBER).orElseThrow();
    String activationToken =
        accountActivationTokenRepository
            .findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(admin.getId())
            .orElseThrow()
            .getToken();

    ActivateAccountRequest activateRequest = new ActivateAccountRequest();
    activateRequest.setToken(activationToken);
    activateRequest.setNewPassword(NEW_PASSWORD);

    mockMvc
        .perform(
            post("/api/auth/activate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(activateRequest)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    LoginRequest activatedLogin = new LoginRequest();
    activatedLogin.setEmployeeNumber(ADMIN_EMPLOYEE_NUMBER);
    activatedLogin.setPassword(NEW_PASSWORD);

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(activatedLogin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.token").exists())
        .andExpect(jsonPath("$.data.activationRequired").value(false))
        .andExpect(jsonPath("$.data.user.systemRole").value("ADMIN"));
  }

  @Test
  void shouldFailLoginWithBadCredentials() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber(ADMIN_EMPLOYEE_NUMBER);
    request.setPassword("WRONG_PASSWORD");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRejectLoginWithNonSixDigitEmployeeNumber() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber("ADMIN001");
    request.setPassword(INITIAL_PASSWORD);

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest());
  }
}
