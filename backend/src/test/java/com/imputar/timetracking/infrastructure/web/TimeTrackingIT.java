/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class TimeTrackingIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";

  @Autowired private ProjectRepository projectRepository;

  @Autowired private TimeEntryRepository timeEntryRepository;

  private String adminToken;
  private Project testProject;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    adminToken = "Bearer " + login("000001", ADMIN_PASSWORD);

    testProject =
        projectRepository
            .findByCode("PR-TEST")
            .orElseGet(() ->
                projectRepository.save(
                    new Project("PR-TEST", "Proyecto de Prueba", "Descripcion de prueba")));
  }

  @AfterEach
  void tearDown() {
    timeEntryRepository.deleteAll();
  }

  @Test
  void shouldSaveTimeEntryAsPendingAndCheckDatabaseState() throws Exception {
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
        .andExpect(jsonPath("$.data.saved[0].status").value("PENDING"))
        .andExpect(jsonPath("$.data.saved[0].notes").value("Desarrollo y pruebas e2e"));

    List<TimeEntry> allEntries = timeEntryRepository.findAll();
    assertThat(allEntries).hasSize(1);
    assertThat(allEntries.getFirst().getHours()).isEqualByComparingTo("4.5");
    assertThat(allEntries.getFirst().getNotes()).isEqualTo("Desarrollo y pruebas e2e");
    assertThat(allEntries.getFirst().getProjectId()).isEqualTo(testProject.getId());
    assertThat(allEntries.getFirst().getStatus()).isEqualTo(TimeEntryStatus.PENDING);
  }

  @Test
  void shouldRejectFutureDates() throws Exception {
    EntryLine line = new EntryLine();
    line.setProjectId(testProject.getId());
    line.setEntryDate(LocalDate.now().plusDays(2));
    line.setHours(new BigDecimal("2.0"));
    SaveEntriesRequest request = new SaveEntriesRequest(List.of(line));

    mockMvc
        .perform(
            post("/api/time-entries")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldFailWithUnauthorizedWhenTokenIsMissing() throws Exception {
    EntryLine line = new EntryLine();
    line.setProjectId(testProject.getId());
    line.setEntryDate(LocalDate.now());
    line.setHours(new BigDecimal("4.5"));
    SaveEntriesRequest request = new SaveEntriesRequest(List.of(line));

    mockMvc
        .perform(
            post("/api/time-entries")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized());
  }
}
