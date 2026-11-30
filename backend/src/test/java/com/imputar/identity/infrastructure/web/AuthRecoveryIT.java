/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.PasswordResetToken;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

@AutoConfigureMockMvc
class AuthRecoveryIT extends AbstractIntegrationTest {

  private static final String EMPLOYEE = "910201";
  private static final String PASSWORD = "UserPass123";
  private static final String NEW_PASSWORD = "NuevaPass123";
  private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([0-9a-fA-F-]{36})");

  private User user;
  private String userBearer;

  @BeforeEach
  void setUp() throws Exception {
    user = createActiveUser(EMPLOYEE, PASSWORD, SystemRole.USER);
    userBearer = bearer(EMPLOYEE, PASSWORD);
  }

  @Test
  void shouldSendResetEmailAndResetThePassword() throws Exception {
    requestReset(EMPLOYEE).andExpect(status().isOk());
    String token = resetTokenFor(EMPLOYEE + "@test.com");

    resetPassword(token, NEW_PASSWORD)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    assertThat(login(EMPLOYEE, NEW_PASSWORD)).isNotBlank();
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(EMPLOYEE, PASSWORD)))
        .andExpect(status().isUnauthorized());
    resetPassword(token, NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldReturnGenericResponseForUnknownOrInactiveAccounts() throws Exception {
    requestReset("919999").andExpect(status().isOk());

    User inactive = createActiveUser("910202", PASSWORD, SystemRole.USER);
    inactive.setActive(false);
    userRepository.save(inactive);
    requestReset("910202").andExpect(status().isOk());
  }

  @Test
  void shouldRejectExpiredAndUnknownResetTokens() throws Exception {
    passwordResetTokenRepository.save(
        new PasswordResetToken(user, "expired-token", OffsetDateTime.now().minusHours(1)));

    resetPassword("expired-token", NEW_PASSWORD).andExpect(status().isBadRequest());
    resetPassword("unknown-token", NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldChangePasswordWithTheCurrentOne() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/change-password")
                .header(HttpHeaders.AUTHORIZATION, userBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"currentPassword\":\""
                        + PASSWORD
                        + "\",\"newPassword\":\""
                        + NEW_PASSWORD
                        + "\"}"))
        .andExpect(status().isOk());

    assertThat(login(EMPLOYEE, NEW_PASSWORD)).isNotBlank();
  }

  @Test
  void shouldRejectChangePasswordWithWrongCurrentPasswordOrWithoutToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/change-password")
                .header(HttpHeaders.AUTHORIZATION, userBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"currentPassword\":\"wrong-password\",\"newPassword\":\""
                        + NEW_PASSWORD
                        + "\"}"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            post("/api/auth/change-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"currentPassword\":\""
                        + PASSWORD
                        + "\",\"newPassword\":\""
                        + NEW_PASSWORD
                        + "\"}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldBlockChangePasswordForFirstLoginJwt() throws Exception {
    User pending = createFirstLoginUser("910203");
    String pendingBearer = "Bearer " + jwtForFirstLogin(pending);

    mockMvc
        .perform(
            post("/api/auth/change-password")
                .header(HttpHeaders.AUTHORIZATION, pendingBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"currentPassword\":\"910203\",\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldLogoutAndExposeCurrentUser() throws Exception {
    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, userBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.employeeNumber").value(EMPLOYEE));
    mockMvc
        .perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, userBearer))
        .andExpect(status().isOk());
  }

  private org.springframework.test.web.servlet.ResultActions requestReset(String employeeNumber)
      throws Exception {
    return mockMvc.perform(
        post("/api/auth/forgot-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"employeeNumber\":\"" + employeeNumber + "\"}"));
  }

  private org.springframework.test.web.servlet.ResultActions resetPassword(
      String token, String newPassword) throws Exception {
    return mockMvc.perform(
        post("/api/auth/reset-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}"));
  }

  private String loginBody(String employeeNumber, String password) {
    return "{\"employeeNumber\":\"" + employeeNumber + "\",\"password\":\"" + password + "\"}";
  }

  private String resetTokenFor(String address) {
    awaitEmailTo(address, "Restablecimiento");
    for (JsonNode message : maildevMessages()) {
      if (message.path("to").toString().contains(address)) {
        Matcher matcher = TOKEN_PATTERN.matcher(message.path("text").asString());
        if (matcher.find()) {
          return matcher.group(1);
        }
      }
    }
    throw new AssertionError("No reset token found for " + address);
  }
}
