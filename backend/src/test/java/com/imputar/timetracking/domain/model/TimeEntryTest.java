/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TimeEntryTest {

  @Test
  void shouldUpdateHoursAndNotesAndModifiedBy() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2026, 3, 10);
    UUID modifiedBy = UUID.randomUUID();

    TimeEntry entry = TimeEntry.builder()
        .userId(userId)
        .projectId(projectId)
        .entryDate(date)
        .hours(new BigDecimal("4.0"))
        .notes("Initial notes")
        .build();

    entry.update(new BigDecimal("6.5"), "Updated notes", modifiedBy);

    assertThat(entry.getHours()).isEqualByComparingTo("6.5");
    assertThat(entry.getNotes()).isEqualTo("Updated notes");
    assertThat(entry.getLastModifiedBy()).isEqualTo(modifiedBy);
  }

  @Test
  void shouldUpdateProject() {
    UUID initialProject = UUID.randomUUID();
    UUID newProject = UUID.randomUUID();

    TimeEntry entry = TimeEntry.builder()
        .projectId(initialProject)
        .build();

    entry.updateProject(newProject);

    assertThat(entry.getProjectId()).isEqualTo(newProject);
  }

  @Test
  void shouldUpdateDate() {
    LocalDate initialDate = LocalDate.of(2026, 3, 10);
    LocalDate newDate = LocalDate.of(2026, 3, 11);

    TimeEntry entry = TimeEntry.builder()
        .entryDate(initialDate)
        .build();

    entry.updateDate(newDate);

    assertThat(entry.getEntryDate()).isEqualTo(newDate);
  }
}

