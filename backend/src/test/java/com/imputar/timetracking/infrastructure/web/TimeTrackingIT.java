/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class TimeTrackingIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @Autowired private ProjectRepository projectRepository;

  @Autowired private TimeEntryRepository timeEntryRepository;

  private String adminToken;
  private Project testProject;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();

    if (testProject == null) {
      testProject =
          projectRepository.save(
              new Project("PR-TEST", "Proyecto de Prueba", "Descripcion de prueba"));
    }

    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber("ADMIN001");
    request.setPassword("ADMIN001");

    String response =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
            .andReturn()
            .getResponse()
            .getContentAsString();

    adminToken = "Bearer " + objectMapper.readTree(response).path("data").path("token").asText();
  }

  @AfterEach
  void tearDown() {
    timeEntryRepository.deleteAll();
    if (testProject != null) {
      projectRepository.delete(testProject);
      testProject = null;
    }
  }

  @Test
  void shouldSaveTimeEntrySuccessfullyAndCheckDatabaseState() throws Exception {
    EntryLine line = new EntryLine();
    line.setProjectId(testProject.getId());
    line.setEntryDate(LocalDate.now());
    line.setHours(new BigDecimal("4.5"));
    line.setNotes("Desarrollo y pruebas e2e");
    SaveEntriesRequest request = new SaveEntriesRequest(List.of(line));

    mockMvc
        .perform(
            post("/api/time-entries")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.saved[0].hours").value(4.5))
        .andExpect(jsonPath("$.data.saved[0].notes").value("Desarrollo y pruebas e2e"));

    List<TimeEntry> allEntries = timeEntryRepository.findAll();
    assertThat(allEntries).hasSize(1);
    assertThat(allEntries.getFirst().getHours()).isEqualByComparingTo("4.5");
    assertThat(allEntries.getFirst().getNotes()).isEqualTo("Desarrollo y pruebas e2e");
    assertThat(allEntries.getFirst().getProjectId()).isEqualTo(testProject.getId());
  }

  @Test
  void shouldFailWithUnauthorizedWhenTokenIsMissing() throws Exception {
    EntryLine line = new EntryLine();
    line.setProjectId(testProject.getId());
    line.setEntryDate(LocalDate.now());
    line.setHours(new BigDecimal("4.5"));
    line.setNotes("Oops");
    SaveEntriesRequest request = new SaveEntriesRequest(List.of(line));

    mockMvc
        .perform(
            post("/api/time-entries")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(
            status()
                .isForbidden()); // JWT Auth Filter typically returns 403 when Spring Security kicks
                                 // in.
  }
}
