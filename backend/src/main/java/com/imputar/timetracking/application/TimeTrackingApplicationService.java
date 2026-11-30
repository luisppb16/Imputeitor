/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application;

import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.reporting.domain.model.AuditEventType;
import com.imputar.timetracking.application.dto.ApprovalRequest;
import com.imputar.timetracking.application.dto.BulkApprovalRequest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.SaveEntriesResponse;
import com.imputar.timetracking.application.dto.TimeEntryDto;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.application.dto.ValidationWarning;
import com.imputar.timetracking.application.mapper.TimeEntryMapper;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import com.imputar.timetracking.domain.repository.TimeEntrySpecifications;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TimeTrackingApplicationService {
  private static final String ENTITY_NAME = "TimeEntry";
  private static final String ENTRY_NOT_FOUND = "Imputacion no encontrada";
  private static final String HOURS_POSITIVE = "Las horas deben ser mayores que cero";
  private static final String DAILY_LIMIT_PREFIX =
      "Las horas no pueden superar el maximo diario de ";
  private static final String FUTURE_DATE = "La fecha de la imputacion no puede ser futura";
  private static final String PROJECT_INACTIVE = "El proyecto no esta activo";
  private static final String DUPLICATE_ENTRY =
      "Ya existe una imputación para el proyecto y fecha: ";
  private static final String INVALID_APPROVAL_STATUS = "El estado de aprobacion no es valido";

  private final TimeEntryRepository timeEntryRepository;
  private final ProjectRepository projectRepository;
  private final WeeklyTargetConfigRepository weeklyTargetConfigRepository;
  private final AuditApplicationService auditApplicationService;
  private final TimeEntryMapper timeEntryMapper;

  public List<TimeEntryDto> getMyEntries(UUID userId, LocalDate from, LocalDate to) {
    return timeEntryRepository
        .findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(userId, from, to)
        .stream()
        .map(timeEntryMapper::toDto)
        .toList();
  }

  public List<TimeEntryDto> getAllEntries(LocalDate from, LocalDate to) {
    return timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to).stream()
        .map(timeEntryMapper::toDto)
        .toList();
  }

  public List<TimeEntryDto> getTeamEntries(
      List<UUID> userIds, UUID projectId, TimeEntryStatus status, LocalDate from, LocalDate to) {
    Specification<TimeEntry> spec = TimeEntrySpecifications.entryDateBetween(from, to);
    if (userIds != null && !userIds.isEmpty()) {
      spec = spec.and(TimeEntrySpecifications.userIdIn(userIds));
    }
    if (projectId != null) {
      spec = spec.and(TimeEntrySpecifications.hasProjectId(projectId));
    }
    if (status != null) {
      spec = spec.and(TimeEntrySpecifications.hasStatus(status));
    }
    return timeEntryRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "entryDate")).stream()
        .map(timeEntryMapper::toDto)
        .toList();
  }

  @Transactional
  public SaveEntriesResponse saveEntries(UUID userId, SaveEntriesRequest request, String ip) {
    if (request.entries() == null || request.entries().isEmpty()) {
      return SaveEntriesResponse.builder().saved(List.of()).warnings(List.of()).build();
    }

    WeeklyTargetConfig config = getConfig();
    Map<UUID, Project> projects = new HashMap<>();
    Set<ProjectDateKey> batchKeys = new HashSet<>();
    Map<LocalDate, BigDecimal> dailyTotals = new HashMap<>();

    for (EntryLine line : request.entries()) {
      validateLine(userId, line, config, projects, batchKeys);
      dailyTotals.merge(line.getEntryDate(), line.getHours(), BigDecimal::add);
    }

    dailyTotals.keySet().stream()
        .sorted()
        .forEach(date -> timeEntryRepository.lockDailyTotal(userId + ":" + date));

    dailyTotals.forEach((date, total) -> {
      BigDecimal existing = timeEntryRepository.sumHoursByUserAndDate(userId, date);
      BigDecimal totalWithExisting = existing.add(total);
      if (totalWithExisting.compareTo(config.getDailyMaxHours()) > 0) {
        throw new IllegalArgumentException(
            "El "
                + date
                + " supera el maximo diario de "
                + config.getDailyMaxHours()
                + "h (total: "
                + totalWithExisting
                + "h)");
      }
    });

    List<TimeEntryDto> saved = new ArrayList<>();
    for (EntryLine line : request.entries()) {
      TimeEntry entry =
          TimeEntry.builder()
              .userId(userId)
              .projectId(line.getProjectId())
              .entryDate(line.getEntryDate())
              .hours(line.getHours())
              .notes(line.getNotes())
              .status(TimeEntryStatus.PENDING)
              .build();
      saved.add(timeEntryMapper.toDto(timeEntryRepository.save(entry)));
    }

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("SAVE_TIME_ENTRY")
            .userId(userId)
            .targetType(ENTITY_NAME)
            .newValue(saved.size() + " entradas")
            .ipAddress(ip)
            .description("Imputacion guardada")
            .build());

    List<ValidationWarning> warnings = buildWeeklyWarnings(userId, request, config, projects);

    return SaveEntriesResponse.builder().saved(saved).warnings(warnings).build();
  }

  @Transactional
  public TimeEntryDto approveEntry(
      UUID entryId, ApprovalRequest request, UUID reviewerId, String ip) {
    BulkApprovalRequest bulkRequest = new BulkApprovalRequest();
    bulkRequest.setEntryIds(List.of(entryId));
    bulkRequest.setStatus(request.getStatus());
    bulkRequest.setReason(request.getReason());
    return approveEntries(bulkRequest, reviewerId, ip).getFirst();
  }

  @Transactional
  public List<TimeEntryDto> approveEntries(
      BulkApprovalRequest request, UUID reviewerId, String ip) {
    TimeEntryStatus target = request.getStatus();
    if (target == TimeEntryStatus.PENDING) {
      throw new IllegalArgumentException(INVALID_APPROVAL_STATUS);
    }
    if (target == TimeEntryStatus.REJECTED
        && (request.getReason() == null || request.getReason().isBlank())) {
      throw new IllegalArgumentException("El motivo es obligatorio para rechazar una imputacion");
    }

    List<TimeEntry> entries = timeEntryRepository.findAllByIdForUpdate(request.getEntryIds());
    if (entries.size() != request.getEntryIds().size()) {
      throw new EntityNotFoundException("Alguna de las imputaciones no existe");
    }

    for (TimeEntry entry : entries) {
      applyApproval(entry, target, request.getReason(), reviewerId);
    }

    List<TimeEntry> saved = timeEntryRepository.saveAll(entries);
    for (TimeEntry entry : saved) {
      auditApplicationService.log(
          AuditLogEntry.builder()
              .eventType(eventTypeFor(target).name())
              .userId(reviewerId)
              .targetId(entry.getId().toString())
              .targetType(ENTITY_NAME)
              .newValue(target.name())
              .ipAddress(ip)
              .description(descriptionFor(target, request.getReason()))
              .build());
    }

    return saved.stream().map(timeEntryMapper::toDto).toList();
  }

  @Transactional
  public TimeEntryDto updateEntry(
      UUID entryId, UpdateTimeEntryRequest req, UUID requesterId, boolean isAdmin, String ip) {
    TimeEntry entry =
        timeEntryRepository
            .findByIdForUpdate(entryId)
            .orElseThrow(() -> new EntityNotFoundException(ENTRY_NOT_FOUND));

    requireCanModify(entry, requesterId, isAdmin);

    if (isAdmin && (req.getReason() == null || req.getReason().isBlank())) {
      throw new IllegalArgumentException("El motivo es obligatorio para modificar imputaciones");
    }

    WeeklyTargetConfig config = getConfig();
    BigDecimal newHours = req.getHours() != null ? req.getHours() : entry.getHours();
    LocalDate newDate = req.getEntryDate() != null ? req.getEntryDate() : entry.getEntryDate();
    UUID newProjectId = req.getProjectId() != null ? req.getProjectId() : entry.getProjectId();

    validateUpdate(entry, newHours, newDate, newProjectId, config);

    String oldValue = entry.getStatus() + " " + entry.getHours() + "h - " + entry.getEntryDate();
    entry.update(newHours, req.getNotes() != null ? req.getNotes() : entry.getNotes(), requesterId);
    entry.updateProject(newProjectId);
    entry.updateDate(newDate);

    if (!isAdmin && entry.getStatus() == TimeEntryStatus.REJECTED) {
      entry.resetToPending();
    }

    entry = timeEntryRepository.save(entry);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("EDIT_TIME_ENTRY")
            .userId(requesterId)
            .targetId(entryId.toString())
            .targetType(ENTITY_NAME)
            .oldValue(oldValue)
            .newValue(entry.getStatus() + " " + entry.getHours() + "h - " + entry.getEntryDate())
            .ipAddress(ip)
            .description(
                isAdmin ? "Editado por admin: " + req.getReason() : "Editado por el empleado")
            .build());

    return timeEntryMapper.toDto(entry);
  }

  @Transactional
  public void deleteEntry(
      UUID entryId, UUID requesterId, boolean isAdmin, String reason, String ip) {
    TimeEntry entry =
        timeEntryRepository
            .findByIdForUpdate(entryId)
            .orElseThrow(() -> new EntityNotFoundException(ENTRY_NOT_FOUND));

    requireCanModify(entry, requesterId, isAdmin);

    if (isAdmin && (reason == null || reason.isBlank())) {
      throw new IllegalArgumentException("El motivo es obligatorio para eliminar imputaciones");
    }

    String oldValue = entry.getStatus() + " " + entry.getHours() + "h - " + entry.getEntryDate();
    timeEntryRepository.delete(entry);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("DELETE_TIME_ENTRY")
            .userId(requesterId)
            .targetId(entryId.toString())
            .targetType(ENTITY_NAME)
            .oldValue(oldValue)
            .ipAddress(ip)
            .description(isAdmin ? "Eliminado por admin: " + reason : "Eliminado por el empleado")
            .build());
  }

  private void validateLine(
      UUID userId,
      EntryLine line,
      WeeklyTargetConfig config,
      Map<UUID, Project> projects,
      Set<ProjectDateKey> batchKeys) {
    requirePositiveHours(line.getHours());
    if (line.getHours().compareTo(config.getDailyMaxHours()) > 0) {
      throw new IllegalArgumentException(DAILY_LIMIT_PREFIX + config.getDailyMaxHours() + "h");
    }
    requireNotFutureDate(line.getEntryDate());
    Project project = loadProject(line.getProjectId(), projects);
    if (!project.isActive()) {
      throw new IllegalArgumentException(PROJECT_INACTIVE);
    }
    if (!batchKeys.add(new ProjectDateKey(line.getProjectId(), line.getEntryDate()))) {
      throw new IllegalArgumentException(
          "Hay lineas duplicadas para el proyecto y fecha: " + line.getEntryDate());
    }
    if (timeEntryRepository.existsByUserIdAndProjectIdAndEntryDate(
        userId, line.getProjectId(), line.getEntryDate())) {
      throw new IllegalArgumentException(DUPLICATE_ENTRY + line.getEntryDate());
    }
  }

  private void validateUpdate(
      TimeEntry entry,
      BigDecimal hours,
      LocalDate entryDate,
      UUID projectId,
      WeeklyTargetConfig config) {
    requirePositiveHours(hours);
    if (hours.compareTo(config.getDailyMaxHours()) > 0) {
      throw new IllegalArgumentException(DAILY_LIMIT_PREFIX + config.getDailyMaxHours() + "h");
    }
    lockDailyEntry(entry.getUserId(), entry.getEntryDate(), entryDate);
    BigDecimal existing =
        timeEntryRepository.sumHoursByUserAndDateExcluding(
            entry.getUserId(), entryDate, entry.getId());
    if (existing.add(hours).compareTo(config.getDailyMaxHours()) > 0) {
      throw new IllegalArgumentException(
          "El "
              + entryDate
              + " supera el maximo diario de "
              + config.getDailyMaxHours()
              + "h (total: "
              + existing.add(hours)
              + "h)");
    }
    requireNotFutureDate(entryDate);
    Project project = loadProject(projectId, new HashMap<>());
    if (!projectId.equals(entry.getProjectId()) && !project.isActive()) {
      throw new IllegalArgumentException(PROJECT_INACTIVE);
    }
    if (timeEntryRepository.existsByUserIdAndProjectIdAndEntryDateAndIdNot(
        entry.getUserId(), projectId, entryDate, entry.getId())) {
      throw new IllegalArgumentException(DUPLICATE_ENTRY + entryDate);
    }
  }

  private Project loadProject(UUID projectId, Map<UUID, Project> projects) {
    return projects.computeIfAbsent(
        projectId,
        id ->
            projectRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Proyecto no encontrado")));
  }

  private void requirePositiveHours(BigDecimal hours) {
    if (hours == null || hours.compareTo(BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException(HOURS_POSITIVE);
    }
  }

  private void requireNotFutureDate(LocalDate entryDate) {
    if (entryDate == null || entryDate.isAfter(LocalDate.now())) {
      throw new IllegalArgumentException(FUTURE_DATE);
    }
  }

  private void lockDailyEntry(UUID userId, LocalDate currentDate, LocalDate newDate) {
    if (currentDate.equals(newDate)) {
      timeEntryRepository.lockDailyTotal(userId + ":" + newDate);
      return;
    }
    LocalDate first = currentDate.isBefore(newDate) ? currentDate : newDate;
    LocalDate second = currentDate.isBefore(newDate) ? newDate : currentDate;
    timeEntryRepository.lockDailyTotal(userId + ":" + first);
    timeEntryRepository.lockDailyTotal(userId + ":" + second);
  }

  private void requireCanModify(TimeEntry entry, UUID requesterId, boolean isAdmin) {
    boolean owner = entry.getUserId().equals(requesterId);
    if (!isAdmin && !owner) {
      throw new AccessDeniedException("No puedes modificar imputaciones de otro usuario");
    }
    if (!isAdmin && !entry.isEditableByOwner()) {
      throw new AccessDeniedException("Solo puedes modificar imputaciones pendientes o rechazadas");
    }
  }

  private void applyApproval(
      TimeEntry entry, TimeEntryStatus target, String reason, UUID reviewerId) {
    switch (target) {
      case APPROVED -> {
        if (entry.getStatus() != TimeEntryStatus.PENDING) {
          throw new IllegalStateException("Solo se pueden aprobar imputaciones pendientes");
        }
        entry.approve(reviewerId);
      }
      case REJECTED -> {
        if (entry.getStatus() != TimeEntryStatus.PENDING) {
          throw new IllegalStateException("Solo se pueden rechazar imputaciones pendientes");
        }
        entry.reject(reviewerId, reason);
      }
      case CLOSED -> {
        if (entry.getStatus() != TimeEntryStatus.APPROVED) {
          throw new IllegalStateException("Solo se pueden cerrar imputaciones aprobadas");
        }
        entry.close(reviewerId);
      }
      default -> throw new IllegalArgumentException(INVALID_APPROVAL_STATUS);
    }
  }

  private AuditEventType eventTypeFor(TimeEntryStatus status) {
    return switch (status) {
      case APPROVED -> AuditEventType.APPROVE_TIME_ENTRY;
      case REJECTED -> AuditEventType.REJECT_TIME_ENTRY;
      default -> AuditEventType.CLOSE_TIME_ENTRY;
    };
  }

  private String descriptionFor(TimeEntryStatus status, String reason) {
    return switch (status) {
      case APPROVED -> "Imputacion aprobada";
      case REJECTED -> "Imputacion rechazada: " + reason;
      default -> "Imputacion cerrada";
    };
  }

  private List<ValidationWarning> buildWeeklyWarnings(
      UUID userId,
      SaveEntriesRequest request,
      WeeklyTargetConfig config,
      Map<UUID, Project> projects) {
    if (!config.isWarnOnExceed()) {
      return List.of();
    }

    Set<ProjectWeekKey> weeks = new HashSet<>();
    for (EntryLine line : request.entries()) {
      LocalDate weekStart = line.getEntryDate().with(WeekFields.ISO.dayOfWeek(), 1);
      weeks.add(new ProjectWeekKey(line.getProjectId(), weekStart));
    }

    List<ValidationWarning> warnings = new ArrayList<>();
    weeks.forEach(key -> {
      LocalDate weekEnd = key.weekStart().with(WeekFields.ISO.dayOfWeek(), 7);
      BigDecimal total =
          timeEntryRepository.sumHoursByUserAndProjectAndWeek(
              userId, key.projectId(), key.weekStart(), weekEnd);
      BigDecimal target = resolveTarget(config, projects.get(key.projectId()));
      if (total.compareTo(target) < 0) {
        warnings.add(
            ValidationWarning.builder()
                .type("WEEKLY_HOURS_BELOW_TARGET")
                .date(key.weekStart())
                .totalHours(total)
                .limitHours(target)
                .message(
                    "Horas semanales (" + total + "h) por debajo del objetivo (" + target + "h)")
                .build());
      }
    });
    return warnings;
  }

  private BigDecimal resolveTarget(WeeklyTargetConfig config, Project project) {
    if (project != null && project.getWeeklyTargetHoursOverride() != null) {
      return project.getWeeklyTargetHoursOverride();
    }
    return config.getTargetHours();
  }

  private WeeklyTargetConfig getConfig() {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    if (config == null) {
      throw new IllegalStateException(
          "No se encontró configuración de horas semanales. Contacte al administrador.");
    }
    return config;
  }

  private record ProjectDateKey(UUID projectId, LocalDate entryDate) {}

  private record ProjectWeekKey(UUID projectId, LocalDate weekStart) {}
}
