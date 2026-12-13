/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.timetracking.application.dto.ApprovalRequest;
import com.imputar.timetracking.application.dto.BulkApprovalRequest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.SaveEntriesResponse;
import com.imputar.timetracking.application.dto.TimeEntryDto;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.application.mapper.TimeEntryMapper;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TimeTrackingApplicationServiceTest {

  private static final String IP = "127.0.0.1";

  @Mock private TimeEntryRepository timeEntryRepository;

  @Mock private ProjectRepository projectRepository;

  @Mock private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  @Mock private AuditApplicationService auditApplicationService;

  @Mock private TimeEntryMapper timeEntryMapper;

  @InjectMocks private TimeTrackingApplicationService service;

  @BeforeEach
  void setUp() {
    lenient()
        .when(timeEntryRepository.sumHoursByUserAndDateExcluding(any(), any(), any()))
        .thenReturn(BigDecimal.ZERO);
    lenient()
        .when(timeEntryMapper.toDto(any(TimeEntry.class)))
        .thenAnswer(invocation -> {
          TimeEntry entry = invocation.getArgument(0);
          if (entry == null) {
            return null;
          }
          return TimeEntryDto.builder()
              .id(entry.getId())
              .userId(entry.getUserId())
              .projectId(entry.getProjectId())
              .entryDate(entry.getEntryDate())
              .hours(entry.getHours())
              .notes(entry.getNotes())
              .status(entry.getStatus())
              .rejectionReason(entry.getRejectionReason())
              .reviewedBy(entry.getReviewedBy())
              .reviewedAt(entry.getReviewedAt())
              .createdAt(entry.getCreatedAt())
              .updatedAt(entry.getUpdatedAt())
              .lastModifiedBy(entry.getLastModifiedBy())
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
            .status(TimeEntryStatus.PENDING)
            .build();
    ReflectionTestUtils.setField(entry, "id", UUID.randomUUID());
    ReflectionTestUtils.setField(entry, "createdAt", OffsetDateTime.now());
    ReflectionTestUtils.setField(entry, "updatedAt", OffsetDateTime.now());
    return entry;
  }

  private WeeklyTargetConfig config(boolean warnOnExceed) {
    WeeklyTargetConfig config = new WeeklyTargetConfig();
    config.setWarnOnExceed(warnOnExceed);
    config.setDailyMaxHours(new BigDecimal("8.0"));
    config.setTargetHours(new BigDecimal("40.0"));
    return config;
  }

  private Project activeProject() {
    return new Project("PR-1", "Project", "Desc");
  }

  private AuditLogEntry captureAudit() {
    ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
    verify(auditApplicationService, org.mockito.Mockito.atLeastOnce()).log(captor.capture());
    return captor.getValue();
  }

  @Nested
  class SaveEntries {

    @Test
    void shouldReturnEmptyWhenRequestEntriesAreNullOrEmpty() {
      SaveEntriesResponse nullResult =
          service.saveEntries(UUID.randomUUID(), new SaveEntriesRequest(null), IP);
      SaveEntriesResponse emptyResult =
          service.saveEntries(UUID.randomUUID(), new SaveEntriesRequest(List.of()), IP);

      assertThat(nullResult.getSaved()).isEmpty();
      assertThat(emptyResult.getSaved()).isEmpty();
    }

    @Test
    void shouldSaveValidEntriesAsPending() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date)).thenReturn(BigDecimal.ZERO);
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> {
            TimeEntry entry = invocation.getArgument(0);
            ReflectionTestUtils.setField(entry, "id", UUID.randomUUID());
            return entry;
          });

      SaveEntriesResponse result =
          service.saveEntries(
              userId, saveEntriesRequest(entry(projectId, date, "4.0", "Work")), IP);

      assertThat(result.getSaved()).hasSize(1);
      assertThat(result.getSaved().getFirst().getStatus()).isEqualTo(TimeEntryStatus.PENDING);
      assertThat(result.getWarnings()).isEmpty();
    }

    @Test
    void shouldReturnWeeklyWarningUsingProjectOverride() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 16);
      Project project = activeProject();
      project.setWeeklyTargetHoursOverride(new BigDecimal("30.0"));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(true));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date)).thenReturn(new BigDecimal("0"));
      when(timeEntryRepository.sumHoursByUserAndProjectAndWeek(
              userId, projectId, LocalDate.of(2026, 3, 16), LocalDate.of(2026, 3, 22)))
          .thenReturn(new BigDecimal("25.0"));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      SaveEntriesResponse result =
          service.saveEntries(userId, saveEntriesRequest(entry(projectId, date, "5.0", null)), IP);

      assertThat(result.getWarnings())
          .singleElement()
          .satisfies(warning -> {
            assertThat(warning.getType()).isEqualTo("WEEKLY_HOURS_BELOW_TARGET");
            assertThat(warning.getTotalHours()).isEqualByComparingTo("25.0");
            assertThat(warning.getLimitHours()).isEqualByComparingTo("30.0");
          });
    }

    @Test
    void shouldRejectWhenDailyMaximumIsExceeded() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 16);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date))
          .thenReturn(new BigDecimal("6.0"));

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId, saveEntriesRequest(entry(projectId, date, "5.0", null)), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("supera el maximo diario");
    }

    @Test
    void shouldRejectFutureDates() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId,
                  saveEntriesRequest(entry(projectId, LocalDate.now().plusDays(1), "1.0", null)),
                  IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("La fecha de la imputacion no puede ser futura");
    }

    @Test
    void shouldRejectInactiveProjects() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      Project project = activeProject();
      project.setActive(false);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId, saveEntriesRequest(entry(projectId, LocalDate.now(), "1.0", null)), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El proyecto no esta activo");
    }

    @Test
    void shouldRejectDuplicateLinesInTheSameRequest() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.now();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId,
                  saveEntriesRequest(
                      entry(projectId, date, "1.0", null), entry(projectId, date, "2.0", null)),
                  IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("lineas duplicadas");
    }

    @Test
    void shouldRejectDuplicatesAgainstDatabase() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.now();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDate(userId, projectId, date))
          .thenReturn(true);

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId, saveEntriesRequest(entry(projectId, date, "1.0", null)), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Ya existe una imputación");
    }

    @Test
    void shouldRejectNullHoursAndDates() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));

      EntryLine nullHours = entry(projectId, LocalDate.now(), "1.0", null);
      nullHours.setHours(null);
      assertThatThrownBy(() -> service.saveEntries(userId, saveEntriesRequest(nullHours), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Las horas deben ser mayores que cero");

      EntryLine nullDate = entry(projectId, LocalDate.now(), "1.0", null);
      nullDate.setEntryDate(null);
      assertThatThrownBy(() -> service.saveEntries(userId, saveEntriesRequest(nullDate), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("La fecha de la imputacion no puede ser futura");
    }

    @Test
    void shouldWarnUsingTheGlobalTargetWhenProjectHasNoOverride() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 16);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(true));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date)).thenReturn(BigDecimal.ZERO);
      when(timeEntryRepository.sumHoursByUserAndProjectAndWeek(
              userId, projectId, date, LocalDate.of(2026, 3, 22)))
          .thenReturn(new BigDecimal("2.0"));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      SaveEntriesResponse result =
          service.saveEntries(userId, saveEntriesRequest(entry(projectId, date, "2.0", null)), IP);

      assertThat(result.getWarnings())
          .singleElement()
          .satisfies(warning -> {
            assertThat(warning.getType()).isEqualTo("WEEKLY_HOURS_BELOW_TARGET");
            assertThat(warning.getLimitHours()).isEqualByComparingTo("40.0");
          });
    }

    @Test
    void shouldThrowWhenProjectDoesNotExist() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId, saveEntriesRequest(entry(projectId, LocalDate.now(), "1.0", null)), IP))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Proyecto no encontrado");
    }

    @Test
    void shouldSkipWarningsWhenConfigDisablesThem() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 16);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date)).thenReturn(BigDecimal.ZERO);
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      SaveEntriesResponse result =
          service.saveEntries(
              userId, saveEntriesRequest(entry(projectId, date, "2.0", "note")), IP);

      assertThat(result.getWarnings()).isEmpty();
    }

    @Test
    void shouldRejectLineExceedingDailyMaximum() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId, saveEntriesRequest(entry(projectId, LocalDate.now(), "9.0", null)), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Las horas no pueden superar el maximo diario de 8.0h");
    }

    @Test
    void shouldThrowWhenWeeklyTargetConfigIsMissing() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(null);

      assertThatThrownBy(() ->
              service.saveEntries(
                  userId,
                  saveEntriesRequest(entry(projectId, LocalDate.now(), "1.0", null)),
                  IP))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage(
              "No se encontró configuración de horas semanales. Contacte al administrador.");
    }

    @Test
    void shouldNotWarnWhenWeeklyTotalReachesTarget() {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 16);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(true));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.sumHoursByUserAndDate(userId, date)).thenReturn(BigDecimal.ZERO);
      when(timeEntryRepository.sumHoursByUserAndProjectAndWeek(
              userId, projectId, date, LocalDate.of(2026, 3, 22)))
          .thenReturn(new BigDecimal("40.0"));
      when(timeEntryRepository.save(any(TimeEntry.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      SaveEntriesResponse result =
          service.saveEntries(userId, saveEntriesRequest(entry(projectId, date, "4.0", null)), IP);

      assertThat(result.getWarnings()).isEmpty();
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

      List<TimeEntryDto> result =
          service.getMyEntries(userId, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

      assertThat(result)
          .singleElement()
          .satisfies(dto -> assertThat(dto.getHours()).isEqualByComparingTo("3.5"));
    }

    @Test
    void shouldReturnTeamEntriesWithFilters() {
      UUID userId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(userId, UUID.randomUUID(), LocalDate.of(2026, 3, 5), "4.0", "team");
      when(timeEntryRepository.findAll(
              ArgumentMatchers.<Specification<TimeEntry>>any(), any(Sort.class)))
          .thenReturn(List.of(entry));

      List<TimeEntryDto> result =
          service.getTeamEntries(
              List.of(userId),
              UUID.randomUUID(),
              TimeEntryStatus.PENDING,
              LocalDate.of(2026, 3, 1),
              LocalDate.of(2026, 3, 31));

      assertThat(result).hasSize(1);
      assertThat(result.getFirst().getUserId()).isEqualTo(userId);
    }

    @Test
    void shouldReturnAllTeamEntriesWhenFiltersAreAbsent() {
      UUID userId = UUID.randomUUID();
      when(timeEntryRepository.findAll(
              ArgumentMatchers.<Specification<TimeEntry>>any(), any(Sort.class)))
          .thenReturn(
              List.of(timeEntry(userId, UUID.randomUUID(), LocalDate.of(2026, 3, 5), "4.0", null)));

      List<TimeEntryDto> result =
          service.getTeamEntries(
              null, null, null, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

      assertThat(result).hasSize(1);
    }

    @Test
    void shouldReturnAllEntries() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 15), "3.5", "note");
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(
              LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))
          .thenReturn(List.of(entry));

      List<TimeEntryDto> result =
          service.getAllEntries(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

      assertThat(result)
          .singleElement()
          .satisfies(dto -> assertThat(dto.getHours()).isEqualByComparingTo("3.5"));
    }

    @Test
    void shouldIgnoreEmptyUserFilterList() {
      when(timeEntryRepository.findAll(
              ArgumentMatchers.<Specification<TimeEntry>>any(), any(Sort.class)))
          .thenReturn(List.of());

      List<TimeEntryDto> result =
          service.getTeamEntries(
              List.of(), null, null, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

      assertThat(result).isEmpty();
    }
  }

  @Nested
  class Approval {

    @Test
    void shouldApprovePendingEntries() {
      UUID reviewerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      UUID entryId = entry.getId();
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entryId));
      request.setStatus(TimeEntryStatus.APPROVED);
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entryId))).thenReturn(List.of(entry));
      when(timeEntryRepository.saveAll(List.of(entry))).thenReturn(List.of(entry));

      List<TimeEntryDto> result = service.approveEntries(request, reviewerId, IP);

      assertThat(entry.getStatus()).isEqualTo(TimeEntryStatus.APPROVED);
      assertThat(entry.getReviewedBy()).isEqualTo(reviewerId);
      assertThat(result).hasSize(1);
      AuditLogEntry audit = captureAudit();
      assertThat(audit.eventType()).isEqualTo("APPROVE_TIME_ENTRY");
    }

    @Test
    void shouldRejectPendingAsApprovalTarget() {
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(UUID.randomUUID()));
      request.setStatus(TimeEntryStatus.PENDING);

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El estado de aprobacion no es valido");
    }

    @Test
    void shouldRejectWhenReasonIsMissing() {
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(UUID.randomUUID()));
      request.setStatus(TimeEntryStatus.REJECTED);

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El motivo es obligatorio para rechazar una imputacion");
    }

    @Test
    void shouldRejectPendingEntriesWithReason() {
      UUID reviewerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      UUID entryId = entry.getId();
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entryId));
      request.setStatus(TimeEntryStatus.REJECTED);
      request.setReason("Horas incorrectas");
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entryId))).thenReturn(List.of(entry));
      when(timeEntryRepository.saveAll(List.of(entry))).thenReturn(List.of(entry));

      service.approveEntries(request, reviewerId, IP);

      assertThat(entry.getStatus()).isEqualTo(TimeEntryStatus.REJECTED);
      assertThat(entry.getRejectionReason()).isEqualTo("Horas incorrectas");
    }

    @Test
    void shouldCloseApprovedEntries() {
      UUID reviewerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      entry.approve(reviewerId);
      UUID entryId = entry.getId();
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entryId));
      request.setStatus(TimeEntryStatus.CLOSED);
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entryId))).thenReturn(List.of(entry));
      when(timeEntryRepository.saveAll(List.of(entry))).thenReturn(List.of(entry));

      service.approveEntries(request, reviewerId, IP);

      assertThat(entry.getStatus()).isEqualTo(TimeEntryStatus.CLOSED);
      assertThat(captureAudit().eventType()).isEqualTo("CLOSE_TIME_ENTRY");
    }

    @Test
    void shouldRejectClosingPendingEntries() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      UUID entryId = entry.getId();
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entryId));
      request.setStatus(TimeEntryStatus.CLOSED);
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entryId))).thenReturn(List.of(entry));

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("Solo se pueden cerrar imputaciones aprobadas");
    }

    @Test
    void shouldRejectWhenAnEntryDoesNotExist() {
      UUID existingId = UUID.randomUUID();
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(existingId, UUID.randomUUID()));
      request.setStatus(TimeEntryStatus.APPROVED);
      when(timeEntryRepository.findAllByIdForUpdate(request.getEntryIds()))
          .thenReturn(
              List.of(
                  timeEntry(
                      UUID.randomUUID(),
                      UUID.randomUUID(),
                      LocalDate.of(2026, 3, 10),
                      "2.0",
                      null)));

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Alguna de las imputaciones no existe");
    }

    @Test
    void shouldApproveSingleEntryThroughWrapper() {
      UUID reviewerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      UUID entryId = entry.getId();
      ApprovalRequest request = new ApprovalRequest();
      request.setStatus(TimeEntryStatus.APPROVED);
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entryId))).thenReturn(List.of(entry));
      when(timeEntryRepository.saveAll(List.of(entry))).thenReturn(List.of(entry));

      TimeEntryDto result = service.approveEntry(entryId, request, reviewerId, IP);

      assertThat(result.getStatus()).isEqualTo(TimeEntryStatus.APPROVED);
      assertThat(entry.getReviewedBy()).isEqualTo(reviewerId);
    }

    @Test
    void shouldRejectApprovingNonPendingEntry() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      entry.approve(UUID.randomUUID());
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entry.getId()));
      request.setStatus(TimeEntryStatus.APPROVED);
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entry.getId())))
          .thenReturn(List.of(entry));

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("Solo se pueden aprobar imputaciones pendientes");
    }

    @Test
    void shouldRejectRejectingNonPendingEntry() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", null);
      entry.approve(UUID.randomUUID());
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(entry.getId()));
      request.setStatus(TimeEntryStatus.REJECTED);
      request.setReason("Motivo");
      when(timeEntryRepository.findAllByIdForUpdate(List.of(entry.getId())))
          .thenReturn(List.of(entry));

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("Solo se pueden rechazar imputaciones pendientes");
    }

    @Test
    void shouldRejectBlankReasonForRejectedStatus() {
      BulkApprovalRequest request = new BulkApprovalRequest();
      request.setEntryIds(List.of(UUID.randomUUID()));
      request.setStatus(TimeEntryStatus.REJECTED);
      request.setReason("   ");

      assertThatThrownBy(() -> service.approveEntries(request, UUID.randomUUID(), IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El motivo es obligatorio para rechazar una imputacion");
    }
  }

  @Nested
  class UpdateEntry {

    @Test
    void shouldThrowWhenEntryDoesNotExist() {
      UUID entryId = UUID.randomUUID();
      when(timeEntryRepository.findByIdForUpdate(entryId)).thenReturn(Optional.empty());

      assertThatThrownBy(() ->
              service.updateEntry(
                  entryId, new UpdateTimeEntryRequest(), UUID.randomUUID(), true, IP))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Imputacion no encontrada");
    }

    @Test
    void shouldLetAdminUpdateAnyEntryWithReason() {
      UUID entryId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(UUID.randomUUID(), projectId, date, "2.0", "old");
      ReflectionTestUtils.setField(entry, "id", entryId);
      entry.approve(adminId);
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("7.5"));
      request.setNotes("updated");
      request.setReason("Fix");
      when(timeEntryRepository.findByIdForUpdate(entryId)).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              entry.getUserId(), projectId, date, entryId))
          .thenReturn(false);
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      TimeEntryDto result = service.updateEntry(entryId, request, adminId, true, IP);

      assertThat(result.getHours()).isEqualByComparingTo("7.5");
      assertThat(result.getNotes()).isEqualTo("updated");
      assertThat(entry.getLastModifiedBy()).isEqualTo(adminId);
      assertThat(captureAudit().description()).isEqualTo("Editado por admin: Fix");
    }

    @Test
    void shouldLetOwnerUpdatePendingEntry() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("3.0"));
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              ownerId, projectId, date, entry.getId()))
          .thenReturn(false);
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      TimeEntryDto result = service.updateEntry(entry.getId(), request, ownerId, false, IP);

      assertThat(result.getStatus()).isEqualTo(TimeEntryStatus.PENDING);
      assertThat(entry.getLastModifiedBy()).isEqualTo(ownerId);
    }

    @Test
    void shouldResetRejectedEntryToPendingWhenOwnerEditsIt() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      entry.reject(UUID.randomUUID(), "Horas incorrectas");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("3.0"));
      ReflectionTestUtils.setField(entry, "id", UUID.randomUUID());
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              ownerId, projectId, date, entry.getId()))
          .thenReturn(false);
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      service.updateEntry(entry.getId(), request, ownerId, false, IP);

      assertThat(entry.getStatus()).isEqualTo(TimeEntryStatus.PENDING);
      assertThat(entry.getRejectionReason()).isNull();
      assertThat(entry.getReviewedBy()).isNull();
    }

    @Test
    void shouldUpdateProjectAndDateForOwner() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      UUID newProjectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      LocalDate newDate = LocalDate.of(2026, 3, 11);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setProjectId(newProjectId);
      request.setEntryDate(newDate);
      request.setHours(new BigDecimal("3.0"));
      request.setNotes("updated");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(newProjectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              ownerId, newProjectId, newDate, entry.getId()))
          .thenReturn(false);
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      service.updateEntry(entry.getId(), request, ownerId, false, IP);

      assertThat(entry.getProjectId()).isEqualTo(newProjectId);
      assertThat(entry.getEntryDate()).isEqualTo(newDate);
      assertThat(entry.getNotes()).isEqualTo("updated");
    }

    @Test
    void shouldDenyOwnerEditingApprovedEntry() {
      UUID ownerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(ownerId, UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      entry.approve(UUID.randomUUID());
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(() ->
              service.updateEntry(entry.getId(), new UpdateTimeEntryRequest(), ownerId, false, IP))
          .isInstanceOf(AccessDeniedException.class)
          .hasMessage("Solo puedes modificar imputaciones pendientes o rechazadas");
    }

    @Test
    void shouldDenyUpdatingAnotherUsersEntry() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(() ->
              service.updateEntry(
                  entry.getId(), new UpdateTimeEntryRequest(), UUID.randomUUID(), false, IP))
          .isInstanceOf(AccessDeniedException.class)
          .hasMessage("No puedes modificar imputaciones de otro usuario");
    }

    @Test
    void shouldRequireReasonForAdminUpdates() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(() ->
              service.updateEntry(
                  entry.getId(), new UpdateTimeEntryRequest(), UUID.randomUUID(), true, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El motivo es obligatorio para modificar imputaciones");
    }

    @Test
    void shouldRejectWhenTheUpdatedDayExceedsTheDailyMaximum() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setHours(new BigDecimal("6.0"));
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(timeEntryRepository.sumHoursByUserAndDateExcluding(ownerId, date, entry.getId()))
          .thenReturn(new BigDecimal("5.0"));

      assertThatThrownBy(() -> service.updateEntry(entry.getId(), request, ownerId, false, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("supera el maximo diario");
    }

    @Test
    void shouldRejectDuplicatesWhenChangingProjectOrDate() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setEntryDate(LocalDate.of(2026, 3, 11));
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              ownerId, projectId, LocalDate.of(2026, 3, 11), entry.getId()))
          .thenReturn(true);

      assertThatThrownBy(() -> service.updateEntry(entry.getId(), request, ownerId, false, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Ya existe una imputación");
    }

    @Test
    void shouldRejectMovingEntryToInactiveProject() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      UUID newProjectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      Project inactiveProject = activeProject();
      inactiveProject.setActive(false);
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setProjectId(newProjectId);
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(newProjectId)).thenReturn(Optional.of(inactiveProject));

      assertThatThrownBy(() -> service.updateEntry(entry.getId(), request, ownerId, false, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El proyecto no esta activo");
    }

    @Test
    void shouldLockBothDaysWhenMovingEntryToEarlierDate() {
      UUID ownerId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate date = LocalDate.of(2026, 3, 11);
      LocalDate newDate = LocalDate.of(2026, 3, 10);
      TimeEntry entry = timeEntry(ownerId, projectId, date, "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setEntryDate(newDate);
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config(false));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(activeProject()));
      when(timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
              ownerId, projectId, newDate, entry.getId()))
          .thenReturn(false);
      when(timeEntryRepository.save(entry)).thenReturn(entry);

      service.updateEntry(entry.getId(), request, ownerId, false, IP);

      verify(timeEntryRepository).lockDailyTotal(ownerId + ":" + newDate);
      verify(timeEntryRepository).lockDailyTotal(ownerId + ":" + date);
      assertThat(entry.getEntryDate()).isEqualTo(newDate);
    }

    @Test
    void shouldRequireNonBlankReasonForAdminUpdates() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      UpdateTimeEntryRequest request = new UpdateTimeEntryRequest();
      request.setReason("   ");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(() ->
              service.updateEntry(entry.getId(), request, UUID.randomUUID(), true, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El motivo es obligatorio para modificar imputaciones");
    }
  }

  @Nested
  class DeleteEntry {

    @Test
    void shouldLetAdminDeleteWithReason() {
      UUID adminId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      service.deleteEntry(entry.getId(), adminId, true, "Correccion", IP);

      verify(timeEntryRepository).delete(entry);
      assertThat(captureAudit().description()).isEqualTo("Eliminado por admin: Correccion");
    }

    @Test
    void shouldLetOwnerDeletePendingEntry() {
      UUID ownerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(ownerId, UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      service.deleteEntry(entry.getId(), ownerId, false, null, IP);

      verify(timeEntryRepository).delete(entry);
      assertThat(captureAudit().description()).isEqualTo("Eliminado por el empleado");
    }

    @Test
    void shouldDenyOwnerDeletingApprovedEntry() {
      UUID ownerId = UUID.randomUUID();
      TimeEntry entry =
          timeEntry(ownerId, UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      entry.approve(UUID.randomUUID());
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(() -> service.deleteEntry(entry.getId(), ownerId, false, null, IP))
          .isInstanceOf(AccessDeniedException.class);
      verify(timeEntryRepository, never()).delete(any(TimeEntry.class));
    }

    @Test
    void shouldRequireReasonForAdminDeletes() {
      TimeEntry entry =
          timeEntry(UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 10), "2.0", "old");
      when(timeEntryRepository.findByIdForUpdate(entry.getId())).thenReturn(Optional.of(entry));

      assertThatThrownBy(
              () -> service.deleteEntry(entry.getId(), UUID.randomUUID(), true, null, IP))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El motivo es obligatorio para eliminar imputaciones");
    }
  }
}
