/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.identity.domain.service.HierarchyVisibilityService;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.SaveEntriesResponse;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.application.mapper.TimeEntryMapper;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TimeTrackingApplicationServiceTest {

  @Mock private TimeEntryRepository timeEntryRepository;

  @Mock private ProjectRepository projectRepository;

  @Mock private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  @Mock private HierarchyVisibilityService hierarchyVisibilityService;

  @Mock private AuditApplicationService auditApplicationService;

  @Mock private TimeEntryMapper timeEntryMapper;

  @InjectMocks private TimeTrackingApplicationService service;

  @BeforeEach
  void setUp() {
    // Definimos un comportamiento por defecto para el mapper mockeado
    org.mockito.Mockito.lenient()
        .when(timeEntryMapper.toDto(any(TimeEntry.class)))
        .thenAnswer(
            invocation -> {
              TimeEntry e = invocation.getArgument(0);
              if (e == null) return null;
              return com.imputar.timetracking.application.dto.TimeEntryDto.builder()
                  .id(e.getId())
                  .userId(e.getUserId())
                  .projectId(e.getProjectId())
                  .entryDate(e.getEntryDate())
                  .hours(e.getHours())
                  .notes(e.getNotes())
                  .createdAt(e.getCreatedAt())
                  .updatedAt(e.getUpdatedAt())
                  .lastModifiedBy(e.getLastModifiedBy())
                  .build();
            });
  }

  private SaveEntriesRequest saveEntriesRequest(EntryLine... entries) {
    return new SaveEntriesRequest(List.of(entries));
  }

  private EntryLine entry(UUID projectId, LocalDate date, String hours, String notes) {
    EntryLine line = new EntryLine();
    line.setProjectId(projectId);
    line.setEntryDate(date);
    line.setHours(new BigDecimal(hours));
    line.setNotes(notes);
    return line;
  }

  private TimeEntry timeEntry(
      UUID userId, UUID projectId, LocalDate date, String hours, String notes) {
    TimeEntry entry =
        TimeEntry.builder()
            .userId(userId)
            .projectId(projectId)
            .entryDate(date)
            .hours(new BigDecimal(hours))
            .notes(notes)
            .build();
    ReflectionTestUtils.setField(entry, "createdAt", OffsetDateTime.now());
    ReflectionTestUtils.setField(entry, "updatedAt", OffsetDateTime.now());
    return entry;
  }

  @Nested
  class SaveEntries {

    @Test
    void shouldReturnEmptyWhenRequestEntriesAreNullOrEmpty() {
      SaveEntriesRequest nullReq = new SaveEntriesRequest(null);
      SaveEntriesResponse res1 = service.saveEntries(UUID.randomUUID(), nullReq, "127.0.0.1");
      assertThat(res1.getSaved()).isEmpty();

      SaveEntriesRequest emptyReq = new SaveEntriesRequest(List.of());
      SaveEntriesResponse res2 = service.saveEntries(UUID.randomUUID(), emptyReq, "127.0.0.1");
      assertThat(res2.getSaved()).isEmpty();
    }

    @Test
    void shouldSaveValidEntriesAndReturnThem() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      EntryLine line = new EntryLine();
      line.setProjectId(projectId);
      line.setEntryDate(date);
      line.setHours(new BigDecimal("4.0"));
      line.setNotes("Work");

      SaveEntriesRequest request = new SaveEntriesRequest(List.of(line));

      WeeklyTargetConfig config = new WeeklyTargetConfig();
      config.setWarnOnExceed(false);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);

      when(projectRepository.findById(projectId))
          .thenReturn(Optional.of(new Project("PR-1", "Project", "Desc")));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(
              invocation -> {
                TimeEntry entry = invocation.getArgument(0);
                ReflectionTestUtils.setField(entry, "id", UUID.randomUUID());
                ReflectionTestUtils.setField(entry, "createdAt", OffsetDateTime.now());
                ReflectionTestUtils.setField(entry, "updatedAt", OffsetDateTime.now());
                return entry;
              });

      var result = service.saveEntries(userId, request, "127.0.0.1");

      assertThat(result.getSaved()).hasSize(1);
      assertThat(result.getWarnings()).isEmpty();
    }

    @Test
    void shouldSaveEntriesAndReturnDailyAndWeeklyWarningsWhenConfigured() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      config.setWarnOnExceed(true);
      config.setDailyMaxHours(new BigDecimal("8.0"));
      config.setTargetHours(new BigDecimal("40.0"));
      SaveEntriesRequest request =
          saveEntriesRequest(
              entry(projectId, LocalDate.of(2026, 3, 16), "5.0", "LONGWORDWITHOUTSPACES"));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);
      when(timeEntryRepository.sumHoursByUserAndDate(userId, LocalDate.of(2026, 3, 16)))
          .thenReturn(new BigDecimal("4.0"));
      when(projectRepository.findById(projectId))
          .thenReturn(Optional.of(new Project("PR-1", "Project", "Desc")));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(
              invocation -> {
                TimeEntry entry = invocation.getArgument(0);
                ReflectionTestUtils.setField(entry, "id", UUID.randomUUID());
                ReflectionTestUtils.setField(entry, "createdAt", OffsetDateTime.now());
                ReflectionTestUtils.setField(entry, "updatedAt", OffsetDateTime.now());
                return entry;
              });
      when(timeEntryRepository.sumHoursByUserAndWeek(
              userId, LocalDate.of(2026, 3, 16), LocalDate.of(2026, 3, 22)))
          .thenReturn(new BigDecimal("20.0"));

      var result = service.saveEntries(userId, request, "127.0.0.1");

      assertThat(result.getSaved()).hasSize(1);
      assertThat(result.getWarnings())
          .extracting(warning -> warning.getType())
          .containsExactlyInAnyOrder("DAILY_HOURS_EXCEEDED", "WEEKLY_HOURS_BELOW_TARGET");
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("SAVE_TIME_ENTRY")
                  .userId(userId)
                  .targetType("TimeEntry")
                  .newValue("1 entradas")
                  .ipAddress("127.0.0.1")
                  .description("Imputacion guardada")
                  .build());
    }

    @Test
    void shouldSkipWarningsWhenConfigDisablesThem() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      config.setWarnOnExceed(false);
      SaveEntriesRequest request =
          saveEntriesRequest(entry(projectId, LocalDate.of(2026, 3, 16), "2.0", "note"));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);
      when(projectRepository.findById(projectId))
          .thenReturn(Optional.of(new Project("PR-1", "Project", "Desc")));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      var result = service.saveEntries(userId, request, "127.0.0.1");

      assertThat(result.getWarnings()).isEmpty();
    }

    @Test
    void shouldThrowWhenProjectDoesNotExist() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      config.setWarnOnExceed(false);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);
      when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

      assertThatThrownBy(
              () ->
                  service.saveEntries(
                      userId,
                      saveEntriesRequest(entry(projectId, LocalDate.now(), "1.0", null)),
                      "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Proyecto no encontrado");
    }
  }

  @Nested
  class ReadOperations {

    @Test
    void shouldReturnOwnEntries() {
      UUID userId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(userId, UUID.randomUUID(), LocalDate.of(2026, 3, 15), "3.5", "note");
      when(timeEntryRepository.findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(
              userId, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))
          .thenReturn(List.of(entry));

      var result =
          service.getMyEntries(userId, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

      assertThat(result)
          .singleElement()
          .satisfies(dto -> assertThat(dto.getHours()).isEqualByComparingTo("3.5"));
    }

    @Test
    void shouldFilterVisibleUsersWhenRequesterIsNotAdmin() {
      UUID requesterId = UUID.randomUUID();
      UUID visibleUser = UUID.randomUUID();
      UUID hiddenUser = UUID.randomUUID();
      when(hierarchyVisibilityService.getVisibleUserIds(requesterId))
          .thenReturn(Set.of(requesterId, visibleUser));
      when(timeEntryRepository.findByUserIdInAndEntryDateBetweenOrderByEntryDateDesc(
              List.of(visibleUser), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))
          .thenReturn(
              List.of(
                  timeEntry(
                      visibleUser, UUID.randomUUID(), LocalDate.of(2026, 3, 5), "4.0", "visible")));

      var result =
          service.getEntriesForUsers(
              requesterId,
              false,
              List.of(visibleUser, hiddenUser),
              LocalDate.of(2026, 3, 1),
              LocalDate.of(2026, 3, 31));

      assertThat(result).hasSize(1);
      assertThat(result.getFirst().getUserId()).isEqualTo(visibleUser);
    }

    @Test
    void shouldReturnRequestedUsersUnfilteredWhenRequesterIsAdmin() {
      UUID userId = UUID.randomUUID();
      List<UUID> userIds = List.of(userId);
      when(timeEntryRepository.findByUserIdInAndEntryDateBetweenOrderByEntryDateDesc(
              userIds, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))
          .thenReturn(
              List.of(
                  timeEntry(userId, UUID.randomUUID(), LocalDate.of(2026, 3, 5), "4.0", "admin")));

      var result =
          service.getEntriesForUsers(
              UUID.randomUUID(),
              true,
              userIds,
              LocalDate.of(2026, 3, 1),
              LocalDate.of(2026, 3, 31));

      assertThat(result).hasSize(1);
    }
  }

  @Nested
  class UpdateEntry {

    @Test
    void shouldThrowWhenEntryDoesNotExist() {
      UUID entryId = UUID.randomUUID();
      when(timeEntryRepository.findById(entryId)).thenReturn(Optional.empty());

      assertThatThrownBy(
              () ->
                  service.updateEntry(
                      entryId, new UpdateTimeEntryRequest(), UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Imputacion no encontrada");
    }

    @Test
    void shouldUpdateProvidedFieldsAndAuditIt() {
      UUID entryId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      ReflectionTestUtils.setField(entry, "id", entryId);
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("7.5"));
      request.setNotes("updated");
      request.setProjectId(UUID.randomUUID());
      request.setEntryDate(LocalDate.of(2026, 3, 11));
      request.setAdminReason("Fix");
      when(timeEntryRepository.findById(entryId)).thenReturn(Optional.of(entry));
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      var result = service.updateEntry(entryId, request, adminId, "127.0.0.1");

      assertThat(result.getHours()).isEqualByComparingTo("7.5");
      assertThat(result.getNotes()).isEqualTo("updated");
      assertThat(result.getEntryDate()).isEqualTo(LocalDate.of(2026, 3, 11));
      assertThat(entry.getLastModifiedBy()).isEqualTo(adminId);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("EDIT_TIME_ENTRY")
                  .userId(adminId)
                  .targetId(entryId.toString())
                  .targetType("TimeEntry")
                  .oldValue("2.0h - 2026-03-10")
                  .newValue("7.5h - 2026-03-11")
                  .ipAddress("127.0.0.1")
                  .description("Editado por admin: Fix")
                  .build());
    }

    @Test
    void shouldUpdateToleratingPartialFieldsAndLogAudit() {
      UUID entryId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry =
          TimeEntry.builder()
              .userId(UUID.randomUUID())
              .projectId(projectId)
              .entryDate(date)
              .hours(new BigDecimal("8.0"))
              .notes("Old")
              .build();
      ReflectionTestUtils.setField(entry, "id", entryId);
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("7.5"));
      request.setAdminReason("Partial update");
      when(timeEntryRepository.findById(entryId)).thenReturn(Optional.of(entry));
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      var result = service.updateEntry(entryId, request, adminId, "127.0.0.1");

      assertThat(result.getHours()).isEqualByComparingTo("7.5");
      assertThat(result.getNotes()).isEqualTo("Old");
      assertThat(result.getEntryDate()).isEqualTo(date);
      assertThat(entry.getLastModifiedBy()).isEqualTo(adminId);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("EDIT_TIME_ENTRY")
                  .userId(adminId)
                  .targetId(entryId.toString())
                  .targetType("TimeEntry")
                  .oldValue("8.0h - 2026-03-10")
                  .newValue("7.5h - 2026-03-10")
                  .ipAddress("127.0.0.1")
                  .description("Editado por admin: Partial update")
                  .build());
    }
  }

  @Nested
  class DeleteEntry {

    @Test
    void shouldDeleteEntryAndAuditIt() {
      UUID entryId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      ReflectionTestUtils.setField(entry, "id", entryId);
      when(timeEntryRepository.findById(entryId)).thenReturn(Optional.of(entry));

      service.deleteEntry(entryId, adminId, "127.0.0.1");

      verify(timeEntryRepository).delete(entry);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("DELETE_TIME_ENTRY")
                  .userId(adminId)
                  .targetId(entryId.toString())
                  .targetType("TimeEntry")
                  .oldValue("2.0h - 2026-03-10")
                  .ipAddress("127.0.0.1")
                  .description("Eliminado por admin")
                  .build());
    }
  }
}
