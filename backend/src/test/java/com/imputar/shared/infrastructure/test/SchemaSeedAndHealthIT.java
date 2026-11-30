/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfigureMockMvc
class SchemaSeedAndHealthIT extends AbstractIntegrationTest {

  @Autowired private JdbcTemplate jdbcTemplate;

  private User user;
  private Project project;

  @BeforeEach
  void setUp() {
    timeEntryRepository.deleteAll();
    user = createActiveUser("910901", "UserPass123", SystemRole.USER);
    project = createProject("PR-SCHEMA", "Esquema");
  }

  @Test
  void shouldExposeHealthAndTheExpectedSeed() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());

    List<String> versions =
        jdbcTemplate.queryForList(
            "SELECT version FROM flyway_schema_history WHERE success = true", String.class);
    assertThat(versions).contains("1", "2", "3", "4", "5", "6", "7");

    assertThat(userRepository.findByEmployeeNumber("000001")).isPresent();
    assertThat(userRepository.findByEmployeeNumber("000001").orElseThrow().getEmail())
        .isEqualTo("admin@imputar.com");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT target_hours FROM weekly_target_config LIMIT 1", BigDecimal.class))
        .isEqualByComparingTo("40.0");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_config WHERE event_type = 'LOGIN'", Integer.class))
        .isEqualTo(1);
  }

  @Test
  void shouldEnforceEmployeeNumberFormat() {
    User invalid = new User("ABC123", "schema-invalid@test.com", "hash", "A", "B", SystemRole.USER);

    assertThatThrownBy(() -> userRepository.saveAndFlush(invalid))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void shouldEnforceUniqueTimeEntryPerUserProjectAndDate() {
    LocalDate date = LocalDate.now();
    timeEntryRepository.saveAndFlush(entry(date));

    assertThatThrownBy(() -> timeEntryRepository.saveAndFlush(entry(date)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void shouldEnforceValidTimeEntryStatus() {
    assertThatThrownBy(() ->
            jdbcTemplate.update(
                "INSERT INTO time_entries (user_id, project_id, entry_date, hours, status) VALUES (?, ?, ?, ?, ?)",
                user.getId(),
                project.getId(),
                LocalDate.now(),
                new BigDecimal("1.0"),
                "INVALID"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  private TimeEntry entry(LocalDate date) {
    return TimeEntry.builder()
        .userId(user.getId())
        .projectId(project.getId())
        .entryDate(date)
        .hours(new BigDecimal("1.0"))
        .status(TimeEntryStatus.PENDING)
        .build();
  }
}
