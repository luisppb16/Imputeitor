/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.AccountActivationToken;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class AccountActivationIT extends AbstractIntegrationTest {

  private static final String PENDING_EMPLOYEE = "910001";
  private static final String NEW_PASSWORD = "NuevaPass123";

  @BeforeEach
  void setUp() {
    createFirstLoginUser(PENDING_EMPLOYEE);
  }

  @Test
  void shouldSendActivationLinkAndRotateThePreviousToken() throws Exception {
    requestActivation(PENDING_EMPLOYEE).andExpect(status().isOk());

    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();
    String firstToken = activationTokenOf(user);
    awaitEmailTo(PENDING_EMPLOYEE + "@test.com", "Activación");

    requestActivation(PENDING_EMPLOYEE).andExpect(status().isOk());

    String secondToken = activationTokenOf(user);
    assertThat(secondToken).isNotEqualTo(firstToken);
    assertThat(
            accountActivationTokenRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(
                user.getId()))
        .get()
        .extracting(AccountActivationToken::getToken)
        .isEqualTo(secondToken);
  }

  @Test
  void shouldReturnGenericResponseForUnknownInactiveOrActivatedAccounts() throws Exception {
    requestActivation("919999").andExpect(status().isOk());

    User inactive = createFirstLoginUser("910002");
    inactive.setActive(false);
    userRepository.save(inactive);
    requestActivation("910002").andExpect(status().isOk());
    assertThat(
            accountActivationTokenRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(
                inactive.getId()))
        .isEmpty();

    User activated = createActiveUser("910003", "UserPass123", SystemRole.USER);
    requestActivation("910003").andExpect(status().isOk());
    assertThat(
            accountActivationTokenRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(
                activated.getId()))
        .isEmpty();
  }

  @Test
  void shouldRejectInvalidEmployeeNumber() throws Exception {
    requestActivation("12345").andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectExpiredTokens() throws Exception {
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();
    accountActivationTokenRepository.save(
        new AccountActivationToken(user, "expired-token", OffsetDateTime.now().minusHours(1)));

    activate("expired-token", NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectAlreadyActivatedAccounts() throws Exception {
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();
    accountActivationTokenRepository.save(
        new AccountActivationToken(
            user, "active-account-token", OffsetDateTime.now().plusHours(1)));
    user.completeActivation(passwordEncoder.encode("OldPass123"));
    userRepository.save(user);

    activate("active-account-token", NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectInactiveAccounts() throws Exception {
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();
    accountActivationTokenRepository.save(
        new AccountActivationToken(
            user, "inactive-account-token", OffsetDateTime.now().plusHours(1)));
    user.setActive(false);
    userRepository.save(user);

    activate("inactive-account-token", NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectUsedAndUnknownTokens() throws Exception {
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();
    AccountActivationToken token =
        new AccountActivationToken(user, "reusable-token", OffsetDateTime.now().plusHours(1));
    accountActivationTokenRepository.save(token);

    activate("reusable-token", NEW_PASSWORD).andExpect(status().isOk());
    activate("reusable-token", NEW_PASSWORD).andExpect(status().isBadRequest());
    activate("unknown-token", NEW_PASSWORD).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectWeakPasswords() throws Exception {
    requestActivation(PENDING_EMPLOYEE);
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();

    activate(activationTokenOf(user), "short").andExpect(status().isBadRequest());
  }

  @Test
  void shouldActivateAndLoginWithTheNewPassword() throws Exception {
    requestActivation(PENDING_EMPLOYEE);
    User user = userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow();

    activate(activationTokenOf(user), NEW_PASSWORD)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    assertThat(userRepository.findByEmployeeNumber(PENDING_EMPLOYEE).orElseThrow().isFirstLogin())
        .isFalse();
    assertThat(login(PENDING_EMPLOYEE, NEW_PASSWORD)).isNotBlank();
  }

  private org.springframework.test.web.servlet.ResultActions requestActivation(
      String employeeNumber) throws Exception {
    return mockMvc.perform(
        post("/api/auth/activation/resend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"employeeNumber\":\"" + employeeNumber + "\"}"));
  }

  private org.springframework.test.web.servlet.ResultActions activate(String token, String password)
      throws Exception {
    return mockMvc.perform(
        post("/api/auth/activate")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}"));
  }
}
