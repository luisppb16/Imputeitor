/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class TimeEntryValidationIT extends AbstractIntegrationTest {

  private static final String USER_EMPLOYEE = "910701";
  private static final String PASSWORD = "UserPass123";
  private static final String PROJECT_CODE = "PR-VAL";
  private static final String SECOND_PROJECT_CODE = "PR-VAL-2";
  private static final String INACTIVE_PROJECT_CODE = "PR-VAL-INACTIVE";

  @Autowired private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  private User user;
  private Project project;
  private Project secondProject;
  private Project inactiveProject;
  private String userBearer;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    user = createActiveUser(USER_EMPLOYEE, PASSWORD, SystemRole.USER);
    userBearer = bearer(USER_EMPLOYEE, PASSWORD);
    project = createProject(PROJECT_CODE, "Validaciones");
    secondProject = createProject(SECOND_PROJECT_CODE, "Validaciones 2");
    inactiveProject = createProject(INACTIVE_PROJECT_CODE, "Inactivo");
    inactiveProject.setActive(false);
    projectRepository.save(inactiveProject);
    configureWeekly(true, 40, 10);
  }

  @AfterEach
  void tearDown() {
    timeEntryRepository.deleteAll();
    configureWeekly(true, 40, 10);
  }

  @Test
  void shouldSaveMultipleValidLinesAsPending() throws Exception {
    String body =
        entriesBody(
            line(project.getId(), LocalDate.now(), "2.0"),
            line(secondProject.getId(), LocalDate.now().minusDays(1), "3.0"));

    postEntries(body)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.saved.length()").value(2))
        .andExpect(jsonPath("$.data.saved[0].status").value("PENDING"));
  }

  @Test
  void shouldRejectEmptyEntriesInvalidHoursAndFutureDates() throws Exception {
    postEntries("{\"entries\":[]}").andExpect(status().isBadRequest());
    postEntries(entriesBody(line(project.getId(), LocalDate.now(), "0")))
        .andExpect(status().isBadRequest());
    postEntries(entriesBody(line(project.getId(), LocalDate.now(), "11")))
        .andExpect(status().isBadRequest());
    postEntries(entriesBody(line(project.getId(), LocalDate.now().plusDays(1), "2.0")))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectInactiveAndUnknownProjects() throws Exception {
    postEntries(entriesBody(line(inactiveProject.getId(), LocalDate.now(), "2.0")))
        .andExpect(status().isBadRequest());
    postEntries(entriesBody(line(UUID.randomUUID(), LocalDate.now(), "2.0")))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldRejectDuplicatesInBatchAndAgainstDatabase() throws Exception {
    LocalDate date = LocalDate.now();
    postEntries(entriesBody(line(project.getId(), date, "2.0"), line(project.getId(), date, "3.0")))
        .andExpect(status().isBadRequest());

    createTimeEntry(user, project, date, new BigDecimal("2.0"));
    postEntries(entriesBody(line(project.getId(), date, "3.0"))).andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectWhenTheDailyTotalExceedsTheMaximum() throws Exception {
    LocalDate date = LocalDate.now();
    createTimeEntry(user, project, date, new BigDecimal("6.0"));

    postEntries(entriesBody(line(secondProject.getId(), date, "5.0")))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldWarnWeeklyBelowTargetUsingProjectOverride() throws Exception {
    project.setWeeklyTargetHoursOverride(new BigDecimal("30.0"));
    projectRepository.save(project);

    postEntries(entriesBody(line(project.getId(), LocalDate.now(), "2.0")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.warnings.length()").value(1))
        .andExpect(jsonPath("$.data.warnings[0].type").value("WEEKLY_HOURS_BELOW_TARGET"))
        .andExpect(jsonPath("$.data.warnings[0].limitHours").value(30.0));
  }

  @Test
  void shouldNotWarnWhenTheConfigurationDisablesIt() throws Exception {
    configureWeekly(false, 40, 10);

    postEntries(entriesBody(line(project.getId(), LocalDate.now(), "2.0")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.warnings.length()").value(0));
  }

  private org.springframework.test.web.servlet.ResultActions postEntries(String body)
      throws Exception {
    return mockMvc.perform(
        post("/api/time-entries")
            .header(HttpHeaders.AUTHORIZATION, userBearer)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private String entriesBody(String... entries) {
    return "{\"entries\":[" + String.join(",", entries) + "]}";
  }

  private String line(UUID projectId, LocalDate date, String hours) {
    return "{\"projectId\":\""
        + projectId
        + "\",\"entryDate\":\""
        + date
        + "\",\"hours\":"
        + hours
        + "}";
  }

  private void configureWeekly(boolean warnOnExceed, double target, double dailyMax) {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    config.setWarnOnExceed(warnOnExceed);
    config.setTargetHours(BigDecimal.valueOf(target));
    config.setDailyMaxHours(BigDecimal.valueOf(dailyMax));
    weeklyTargetConfigRepository.save(config);
  }
}
