/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;

@AutoConfigureMockMvc
class TimeEntryQueryIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";
  private static final String FIRST_EMPLOYEE = "910601";
  private static final String SECOND_EMPLOYEE = "910602";
  private static final String PASSWORD = "UserPass123";

  private User firstUser;
  private User secondUser;
  private Project project;
  private String adminBearer;
  private String firstBearer;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    firstUser = createActiveUser(FIRST_EMPLOYEE, PASSWORD, SystemRole.USER);
    secondUser = createActiveUser(SECOND_EMPLOYEE, PASSWORD, SystemRole.USER);
    project = createProject("PR-QUERY", "Consultas");
    adminBearer = bearer("000001", ADMIN_PASSWORD);
    firstBearer = bearer(FIRST_EMPLOYEE, PASSWORD);

    createTimeEntry(firstUser, project, LocalDate.now(), new java.math.BigDecimal("2.0"));
    createTimeEntry(secondUser, project, LocalDate.now(), new java.math.BigDecimal("3.0"));
  }

  @AfterEach
  void tearDown() {
    timeEntryRepository.deleteAll();
  }

  @Test
  void shouldReturnOnlyOwnEntriesInMyRange() throws Exception {
    mockMvc
        .perform(
            get("/api/time-entries/my")
                .param("from", LocalDate.now().minusDays(1).toString())
                .param("to", LocalDate.now().toString())
                .header(HttpHeaders.AUTHORIZATION, firstBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].userId").value(firstUser.getId().toString()));
  }

  @Test
  void shouldReturnEmptyListOutsideTheRange() throws Exception {
    mockMvc
        .perform(
            get("/api/time-entries/my")
                .param("from", LocalDate.now().minusDays(10).toString())
                .param("to", LocalDate.now().minusDays(9).toString())
                .header(HttpHeaders.AUTHORIZATION, firstBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(0));
  }

  @Test
  void shouldFilterTeamEntriesByUserProjectAndStatus() throws Exception {
    mockMvc
        .perform(
            get("/api/time-entries/team")
                .param("userIds", firstUser.getId().toString())
                .param("projectId", project.getId().toString())
                .param("status", "PENDING")
                .param("from", LocalDate.now().minusDays(1).toString())
                .param("to", LocalDate.now().toString())
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].userId").value(firstUser.getId().toString()));

    mockMvc
        .perform(
            get("/api/time-entries/team")
                .param("userIds", secondUser.getId().toString())
                .param("from", LocalDate.now().minusDays(1).toString())
                .param("to", LocalDate.now().toString())
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(1))
        .andExpect(jsonPath("$.data[0].userId").value(secondUser.getId().toString()));
  }

  @Test
  void shouldReturnAllEntriesForAdminAndDenyUsers() throws Exception {
    mockMvc
        .perform(
            get("/api/time-entries/all")
                .param("from", LocalDate.now().minusDays(1).toString())
                .param("to", LocalDate.now().toString())
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.length()").value(2));

    mockMvc
        .perform(
            get("/api/time-entries/all")
                .param("from", LocalDate.now().toString())
                .param("to", LocalDate.now().toString())
                .header(HttpHeaders.AUTHORIZATION, firstBearer))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldRequireAuthenticationForTeamQueries() throws Exception {
    mockMvc
        .perform(
            get("/api/time-entries/team")
                .param("from", LocalDate.now().toString())
                .param("to", LocalDate.now().toString()))
        .andExpect(status().isUnauthorized());
  }
}
