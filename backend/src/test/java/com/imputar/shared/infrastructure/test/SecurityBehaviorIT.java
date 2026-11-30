/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class SecurityBehaviorIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";
  private static final String USER_EMPLOYEE = "910101";
  private static final String USER_PASSWORD = "UserPass123";

  private String userToken;
  private String adminToken;

  @BeforeEach
  void setUp() throws Exception {
    activateAdmin(ADMIN_PASSWORD);
    createActiveUser(USER_EMPLOYEE, USER_PASSWORD, SystemRole.USER);
    userToken = bearer(USER_EMPLOYEE, USER_PASSWORD);
    adminToken = bearer("000001", ADMIN_PASSWORD);
  }

  @Test
  void shouldReturnUnauthorizedWithoutTokenOrWithMalformedToken() throws Exception {
    mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldDenyUserAccessToAdminEndpoints() throws Exception {
    String today = LocalDate.now().toString();

    mockMvc
        .perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/all").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/projects/all").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/hierarchy").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/audit/config").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/time-entries/team")
                .param("from", today)
                .param("to", today)
                .header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/time-entries/all")
                .param("from", today)
                .param("to", today)
                .header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"entryIds\":[\"00000000-0000-0000-0000-000000000000\"],\"status\":\"APPROVED\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/reports/export")
                .param("from", today)
                .param("to", today)
                .header(HttpHeaders.AUTHORIZATION, userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldAllowAdminAccessToAdminEndpoints() throws Exception {
    mockMvc
        .perform(get("/api/users/all").header(HttpHeaders.AUTHORIZATION, adminToken))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/audit/config").header(HttpHeaders.AUTHORIZATION, adminToken))
        .andExpect(status().isOk());
  }

  @Test
  void shouldBlockFirstLoginJwtOnProtectedRoutesButAllowAccountRoutes() throws Exception {
    User pending = createFirstLoginUser("910102");
    String pendingBearer = "Bearer " + jwtForFirstLogin(pending);

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, pendingBearer))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, pendingBearer))
        .andExpect(status().isOk());
    mockMvc
        .perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, pendingBearer))
        .andExpect(status().isOk());
  }

  @Test
  void shouldRejectJwtFromDeactivatedUsers() throws Exception {
    User user = userRepository.findByEmployeeNumber(USER_EMPLOYEE).orElseThrow();
    user.setActive(false);
    userRepository.save(user);

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, userToken))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldAllowConfiguredOriginAndRejectUnknownOrigin() throws Exception {
    mockMvc
        .perform(
            options("/api/projects")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            options("/api/projects")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldExposeHealthWithoutAuthentication() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }
}
