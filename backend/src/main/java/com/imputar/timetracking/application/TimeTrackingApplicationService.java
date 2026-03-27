/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application;

import com.imputar.identity.domain.service.HierarchyVisibilityService;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.timetracking.application.dto.*;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TimeTrackingApplicationService {
  private static final String ENTITY_NAME = "TimeEntry";

  private final TimeEntryRepository timeEntryRepository;
  private final ProjectRepository projectRepository;
  private final WeeklyTargetConfigRepository weeklyTargetConfigRepository;
  private final HierarchyVisibilityService hierarchyVisibilityService;
  private final AuditApplicationService auditApplicationService;

  @Transactional
  public SaveEntriesResponse saveEntries(UUID userId, SaveEntriesRequest request, String ip) {
    if (request.getEntries() == null || request.getEntries().isEmpty()) {
      return SaveEntriesResponse.builder().saved(List.of()).warnings(List.of()).build();
    }

    WeeklyTargetConfig config = getConfig();
    List<TimeEntryDto> saved = new ArrayList<>();
    List<ValidationWarning> warnings = new ArrayList<>();
    Map<LocalDate, BigDecimal> dailyMap = new HashMap<>();
    for (EntryLine l : request.getEntries())
      dailyMap.merge(l.getEntryDate(), l.getHours(), BigDecimal::add);
    if (config.isWarnOnExceed()) {
      dailyMap.forEach(
          (date, total) -> {
            BigDecimal existing = timeEntryRepository.sumHoursByUserAndDate(userId, date);
            BigDecimal ttl = existing.add(total);
            if (ttl.compareTo(config.getDailyMaxHours()) > 0)
              warnings.add(
                  ValidationWarning.builder()
                      .type("DAILY_HOURS_EXCEEDED")
                      .date(date)
                      .totalHours(ttl)
                      .limitHours(config.getDailyMaxHours())
                      .message(
                          "El "
                              + date
                              + " supera el maximo diario de "
                              + config.getDailyMaxHours()
                              + "h (total: "
                              + ttl
                              + "h)")
                      .build());
          });
    }
    for (EntryLine l : request.getEntries()) {
      projectRepository
          .findById(l.getProjectId())
          .orElseThrow(() -> new EntityNotFoundException("Proyecto no encontrado"));
      TimeEntry e =
          new TimeEntry(userId, l.getProjectId(), l.getEntryDate(), l.getHours(), l.getNotes());
      saved.add(toDto(timeEntryRepository.save(e)));
    }
    auditApplicationService.log(
        "SAVE_TIME_ENTRY",
        userId,
        null,
        null,
        ENTITY_NAME,
        null,
        saved.size() + " entradas",
        ip,
        "Imputacion guardada");
    if (config.isWarnOnExceed() && !request.getEntries().isEmpty()) {
      LocalDate d = request.getEntries().getFirst().getEntryDate();
      LocalDate ws = d.with(WeekFields.ISO.dayOfWeek(), 1);
      LocalDate we = d.with(WeekFields.ISO.dayOfWeek(), 7);
      BigDecimal wt = timeEntryRepository.sumHoursByUserAndWeek(userId, ws, we);
      if (wt.compareTo(config.getTargetHours()) < 0)
        warnings.add(
            ValidationWarning.builder()
                .type("WEEKLY_HOURS_BELOW_TARGET")
                .date(d)
                .totalHours(wt)
                .limitHours(config.getTargetHours())
                .message(
                    "Horas semanales ("
                        + wt
                        + "h) por debajo del objetivo ("
                        + config.getTargetHours()
                        + "h)")
                .build());
    }
    return SaveEntriesResponse.builder().saved(saved).warnings(warnings).build();
  }

  public List<TimeEntryDto> getMyEntries(UUID userId, LocalDate from, LocalDate to) {
    return timeEntryRepository
        .findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(userId, from, to)
        .stream()
        .map(this::toDto)
        .toList();
  }

  public List<TimeEntryDto> getEntriesForUsers(
      UUID requesterId, boolean isAdmin, List<UUID> userIds, LocalDate from, LocalDate to) {
    List<UUID> allowed =
        isAdmin
            ? userIds
            : userIds.stream()
                .filter(hierarchyVisibilityService.getVisibleUserIds(requesterId)::contains)
                .toList();
    return timeEntryRepository
        .findByUserIdInAndEntryDateBetweenOrderByEntryDateDesc(allowed, from, to)
        .stream()
        .map(this::toDto)
        .toList();
  }

  public List<TimeEntryDto> getAllEntries(LocalDate from, LocalDate to) {
    return timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to).stream()
        .map(this::toDto)
        .toList();
  }

  @Transactional
  public TimeEntryDto updateEntry(
      UUID entryId, UpdateTimeEntryRequest req, UUID adminId, String ip) {
    TimeEntry e =
        timeEntryRepository
            .findById(entryId)
            .orElseThrow(() -> new EntityNotFoundException("Imputacion no encontrada"));
    String old = e.getHours() + "h - " + e.getEntryDate();
    if (req.getHours() != null) e.setHours(req.getHours());
    if (req.getNotes() != null) e.setNotes(req.getNotes());
    if (req.getProjectId() != null) e.setProjectId(req.getProjectId());
    if (req.getEntryDate() != null) e.setEntryDate(req.getEntryDate());
    e.setLastModifiedBy(adminId);
    e = timeEntryRepository.save(e);
    auditApplicationService.log(
        "EDIT_TIME_ENTRY",
        adminId,
        null,
        entryId.toString(),
        ENTITY_NAME,
        old,
        e.getHours() + "h - " + e.getEntryDate(),
        ip,
        "Editado por admin: " + req.getAdminReason());
    return toDto(e);
  }

  @Transactional
  public void deleteEntry(UUID entryId, UUID adminId, String ip) {
    TimeEntry e =
        timeEntryRepository
            .findById(entryId)
            .orElseThrow(() -> new EntityNotFoundException("Imputacion no encontrada"));
    String old = e.getHours() + "h - " + e.getEntryDate();
    timeEntryRepository.delete(e);
    auditApplicationService.log(
        "DELETE_TIME_ENTRY",
        adminId,
        null,
        entryId.toString(),
        ENTITY_NAME,
        old,
        null,
        ip,
        "Eliminado por admin");
  }

  private WeeklyTargetConfig getConfig() {
    return weeklyTargetConfigRepository.findAll().stream().findFirst()
        .orElseThrow(() -> new IllegalStateException("No se encontró configuración de horas semanales. Contacte al administrador."));
  }

  private TimeEntryDto toDto(TimeEntry e) {
    return TimeEntryDto.builder()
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
  }
}
