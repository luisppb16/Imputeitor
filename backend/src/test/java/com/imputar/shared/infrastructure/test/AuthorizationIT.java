/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class AuthorizationIT extends AbstractIntegrationTest {

  private static final String USER_EMPLOYEE_NUMBER = "900001";
  private static final String USER_PASSWORD = "UserPass123";
  private static final String ADMIN_PASSWORD = "AdminPass123";

  private String userToken;
  private String adminToken;

  @BeforeEach
  void setUp() throws Exception {
    activateAdmin(ADMIN_PASSWORD);
    if (userRepository.findByEmployeeNumber(USER_EMPLOYEE_NUMBER).isEmpty()) {
      createActiveUser(USER_EMPLOYEE_NUMBER, USER_PASSWORD, SystemRole.USER);
    }
    userToken = "Bearer " + login(USER_EMPLOYEE_NUMBER, USER_PASSWORD);
    adminToken = "Bearer " + login("000001", ADMIN_PASSWORD);
  }

  @Test
  void shouldDenyUserAccessToAdminEndpoints() throws Exception {
    String today = LocalDate.now().toString();

    mockMvc
        .perform(get("/api/users").header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/all").header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/time-entries/team")
                .param("from", today)
                .param("to", today)
                .header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/time-entries/all")
                .param("from", today)
                .param("to", today)
                .header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/audit/config").header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/reports/export")
                .param("from", today)
                .param("to", today)
                .param("format", "xlsx")
                .header("Authorization", userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldAllowAdminAccessToAdminEndpoints() throws Exception {
    mockMvc
        .perform(get("/api/users/all").header("Authorization", adminToken))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/audit/config").header("Authorization", adminToken))
        .andExpect(status().isOk());
  }
}
