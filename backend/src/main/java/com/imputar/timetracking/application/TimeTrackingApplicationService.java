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
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.SaveEntriesResponse;
import com.imputar.timetracking.application.dto.TimeEntryDto;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.application.dto.ValidationWarning;
import com.imputar.timetracking.application.mapper.TimeEntryMapper;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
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
  private final TimeEntryMapper timeEntryMapper;

  @Transactional
  public SaveEntriesResponse saveEntries(UUID userId, SaveEntriesRequest request, String ip) {
    if (request.entries() == null || request.entries().isEmpty()) {
      return SaveEntriesResponse.builder().saved(List.of()).warnings(List.of()).build();
    }

    WeeklyTargetConfig config = getConfig();
    List<TimeEntryDto> saved = new ArrayList<>();
    List<ValidationWarning> warnings = new ArrayList<>();
    Map<LocalDate, BigDecimal> dailyMap = new HashMap<>();

    for (EntryLine l : request.entries()) {
      dailyMap.merge(l.getEntryDate(), l.getHours(), BigDecimal::add);
    }

    if (config.isWarnOnExceed()) {
      dailyMap.forEach(
          (LocalDate date, BigDecimal total) -> {
            BigDecimal existing = timeEntryRepository.sumHoursByUserAndDate(userId, date);
            BigDecimal ttl = existing.add(total);
            if (ttl.compareTo(config.getDailyMaxHours()) > 0) {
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
            }
          });
    }

    for (EntryLine l : request.entries()) {
      projectRepository
          .findById(l.getProjectId())
          .orElseThrow(() -> new EntityNotFoundException("Proyecto no encontrado"));

      if (timeEntryRepository.existsByUserIdAndProjectIdAndEntryDate(
          userId, l.getProjectId(), l.getEntryDate())) {
        throw new IllegalArgumentException(
            "Ya existe una imputación para el proyecto y fecha: " + l.getEntryDate());
      }

      TimeEntry e =
          TimeEntry.builder()
              .userId(userId)
              .projectId(l.getProjectId())
              .entryDate(l.getEntryDate())
              .hours(l.getHours())
              .notes(l.getNotes())
              .build();

      saved.add(timeEntryMapper.toDto(timeEntryRepository.save(e)));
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

    if (config.isWarnOnExceed() && !request.entries().isEmpty()) {
      Set<LocalDate> weeksChecked = new HashSet<>();
      for (EntryLine l : request.entries()) {
        LocalDate ws = l.getEntryDate().with(WeekFields.ISO.dayOfWeek(), 1);
        if (weeksChecked.add(ws)) {
          LocalDate we = ws.with(WeekFields.ISO.dayOfWeek(), 7);
          BigDecimal wt = timeEntryRepository.sumHoursByUserAndWeek(userId, ws, we);
          if (wt.compareTo(config.getTargetHours()) < 0) {
            warnings.add(
                ValidationWarning.builder()
                    .type("WEEKLY_HOURS_BELOW_TARGET")
                    .date(ws)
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
        }
      }
    }
    return SaveEntriesResponse.builder().saved(saved).warnings(warnings).build();
  }

  public List<TimeEntryDto> getMyEntries(UUID userId, LocalDate from, LocalDate to) {
    return timeEntryRepository
        .findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(userId, from, to)
        .stream()
        .map(timeEntryMapper::toDto)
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
    if (allowed.isEmpty()) {
      return List.of();
    }
    return timeEntryRepository
        .findByUserIdInAndEntryDateBetweenOrderByEntryDateDesc(allowed, from, to)
        .stream()
        .map(timeEntryMapper::toDto)
        .toList();
  }

  public List<TimeEntryDto> getAllEntries(LocalDate from, LocalDate to) {
    return timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to).stream()
        .map(timeEntryMapper::toDto)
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

    BigDecimal newHours = req.getHours() != null ? req.getHours() : e.getHours();
    String newNotes = req.getNotes() != null ? req.getNotes() : e.getNotes();

    e.update(newHours, newNotes, adminId);

    if (req.getProjectId() != null) {
      e.updateProject(req.getProjectId());
    }
    if (req.getEntryDate() != null) {
      e.updateDate(req.getEntryDate());
    }

    e = timeEntryRepository.save(e);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("EDIT_TIME_ENTRY")
            .userId(adminId)
            .targetId(entryId.toString())
            .targetType(ENTITY_NAME)
            .oldValue(old)
            .newValue(e.getHours() + "h - " + e.getEntryDate())
            .ipAddress(ip)
            .description("Editado por admin: " + req.getAdminReason())
            .build());

    return timeEntryMapper.toDto(e);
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
        AuditLogEntry.builder()
            .eventType("DELETE_TIME_ENTRY")
            .userId(adminId)
            .targetId(entryId.toString())
            .targetType(ENTITY_NAME)
            .oldValue(old)
            .ipAddress(ip)
            .description("Eliminado por admin")
            .build());
  }

  private WeeklyTargetConfig getConfig() {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    if (config == null) {
      throw new IllegalStateException(
          "No se encontró configuración de horas semanales. Contacte al administrador.");
    }
    return config;
  }
}
