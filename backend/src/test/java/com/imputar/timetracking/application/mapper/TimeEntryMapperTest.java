/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.imputar.timetracking.application.dto.TimeEntryDto;
import com.imputar.timetracking.domain.model.TimeEntry;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class TimeEntryMapperTest {

  private TimeEntryMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = Mappers.getMapper(TimeEntryMapper.class);
  }

  @Test
  @DisplayName("should map TimeEntry to TimeEntryDto correctly")
  void should_mapTimeEntryToTimeEntryDtoCorrectly() {
    // Given
    UUID userId = java.util.UUID.randomUUID();
    UUID projectId = java.util.UUID.randomUUID();
    LocalDate entryDate = LocalDate.now();
    BigDecimal hours = new BigDecimal("8.5");
    String notes = "Test notes";
    UUID lastModifiedBy = java.util.UUID.randomUUID();

    TimeEntry entity =
        TimeEntry.builder()
            .userId(userId)
            .projectId(projectId)
            .entryDate(entryDate)
            .hours(hours)
            .notes(notes)
            .lastModifiedBy(lastModifiedBy)
            .build();
    entity.setId(java.util.UUID.randomUUID());

    // When
    TimeEntryDto result = mapper.toDto(entity);

    // Then
    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(entity.getId());
    assertThat(result.getUserId()).isEqualTo(userId);
    assertThat(result.getProjectId()).isEqualTo(projectId);
    assertThat(result.getEntryDate()).isEqualTo(entryDate);
    assertThat(result.getHours()).isEqualTo(hours);
    assertThat(result.getNotes()).isEqualTo(notes);
    assertThat(result.getLastModifiedBy()).isEqualTo(lastModifiedBy);
  }

  @Test
  @DisplayName("should return null when entity is null")
  void should_returnNull_when_entityIsNull() {
    // When
    TimeEntryDto result = mapper.toDto(null);

    // Then
    assertThat(result).isNull();
  }
}
