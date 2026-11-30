/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application;

import com.imputar.projects.application.dto.CreateProjectRequest;
import com.imputar.projects.application.dto.ProjectDto;
import com.imputar.projects.application.dto.UpdateProjectRequest;
import com.imputar.projects.application.dto.WeeklyTargetConfigDto;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectApplicationService {

  private static final String CONFIG_NOT_FOUND = "Configuración no encontrada";

  private final ProjectRepository projectRepository;
  private final WeeklyTargetConfigRepository weeklyTargetConfigRepository;
  private final AuditApplicationService auditApplicationService;

  public List<ProjectDto> listActiveProjects() {
    return projectRepository.findByActiveTrueOrderByNameAsc().stream().map(this::toDto).toList();
  }

  public List<ProjectDto> listAllProjects() {
    return projectRepository.findAll().stream().map(this::toDto).toList();
  }

  @Transactional
  public ProjectDto createProject(CreateProjectRequest request, UUID createdBy, String ipAddress) {
    if (projectRepository.existsByCode(request.getCode())) {
      throw new IllegalArgumentException(
          "Ya existe un proyecto con el código: " + request.getCode());
    }
    Project project = new Project(request.getCode(), request.getName(), request.getDescription());
    if (request.getWeeklyTargetHoursOverride() != null) {
      project.setWeeklyTargetHoursOverride(request.getWeeklyTargetHoursOverride());
    }
    project = projectRepository.save(project);
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("CREATE_PROJECT")
            .userId(createdBy)
            .targetId(project.getId().toString())
            .targetType("Project")
            .newValue(project.getCode())
            .ipAddress(ipAddress)
            .description("Proyecto creado")
            .build());
    return toDto(project);
  }

  @Transactional
  public ProjectDto updateProject(
      UUID id, UpdateProjectRequest request, UUID updatedBy, String ipAddress) {
    Project project =
        projectRepository
            .findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Proyecto no encontrado: " + id));
    String oldCode = project.getCode();
    if (request.getName() != null) project.setName(request.getName());
    if (request.getDescription() != null) project.setDescription(request.getDescription());
    if (request.getActive() != null) project.setActive(request.getActive());
    project.setWeeklyTargetHoursOverride(request.getWeeklyTargetHoursOverride());
    project = projectRepository.save(project);
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("UPDATE_PROJECT")
            .userId(updatedBy)
            .targetId(id.toString())
            .targetType("Project")
            .oldValue(oldCode)
            .newValue(project.getName())
            .ipAddress(ipAddress)
            .description("Proyecto actualizado")
            .build());
    return toDto(project);
  }

  @Transactional
  public com.imputar.shared.infrastructure.web.ApiResponse<Integer> bulkImportProjects(
      InputStream csvStream, UUID importedBy, String ipAddress) {
    int created = 0, updated = 0, failed = 0;
    try (CSVReader reader = new CSVReader(new InputStreamReader(csvStream))) {
      reader.readNext(); // skip header
      String[] line;
      while ((line = reader.readNext()) != null) {
        try {
          if (line.length < 2) {
            failed++;
            continue;
          }
          String code = line[0].trim(), name = line[1].trim();
          String desc = line.length > 2 ? line[2].trim() : null;
          String overrideStr = line.length > 3 ? line[3].trim() : null;
          Optional<Project> existing = projectRepository.findByCode(code);
          if (existing.isPresent()) {
            Project p = existing.get();
            p.setName(name);
            if (desc != null) p.setDescription(desc);
            projectRepository.save(p);
            updated++;
          } else {
            Project p = new Project(code, name, desc);
            if (overrideStr != null && !overrideStr.isBlank())
              p.setWeeklyTargetHoursOverride(new BigDecimal(overrideStr));
            projectRepository.save(p);
            created++;
          }
        } catch (RuntimeException e) {
          failed++;
          log.warn("Error importando proyecto", e);
        }
      }
    } catch (IOException | CsvValidationException | RuntimeException e) {
      throw new IllegalArgumentException("Error al leer el CSV: " + e.getMessage(), e);
    }
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("IMPORT_PROJECTS_CSV")
            .userId(importedBy)
            .newValue("creados=" + created + ",actualizados=" + updated + ",fallidos=" + failed)
            .ipAddress(ipAddress)
            .description("Importación masiva de proyectos CSV")
            .build());
    return com.imputar.shared.infrastructure.web.ApiResponse.ok(
        "Importación completada: "
            + created
            + " creados, "
            + updated
            + " actualizados, "
            + failed
            + " fallidos",
        created + updated);
  }

  public WeeklyTargetConfigDto getWeeklyTargetConfig() {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    if (config == null) {
      throw new EntityNotFoundException(CONFIG_NOT_FOUND);
    }
    return toConfigDto(config);
  }

  @Transactional
  public WeeklyTargetConfigDto updateWeeklyTargetConfig(
      WeeklyTargetConfigDto dto, UUID updatedBy, String ipAddress) {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    if (config == null) {
      throw new EntityNotFoundException(CONFIG_NOT_FOUND);
    }
    String oldVal = config.getTargetHours() + "/" + config.getDailyMaxHours();
    if (dto.getTargetHours() != null) config.setTargetHours(dto.getTargetHours());
    if (dto.getDailyMaxHours() != null) config.setDailyMaxHours(dto.getDailyMaxHours());
    if (dto.getWarnOnExceed() != null) config.setWarnOnExceed(dto.getWarnOnExceed());
    config.setUpdatedBy(updatedBy);
    config = weeklyTargetConfigRepository.save(config);
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("CONFIG_CHANGE")
            .userId(updatedBy)
            .targetId(config.getId().toString())
            .targetType("WeeklyTargetConfig")
            .oldValue(oldVal)
            .newValue(config.getTargetHours() + "/" + config.getDailyMaxHours())
            .ipAddress(ipAddress)
            .description("Config semanal actualizada")
            .build());
    return toConfigDto(config);
  }

  public ProjectDto toDto(Project p) {
    return ProjectDto.builder()
        .id(p.getId())
        .code(p.getCode())
        .name(p.getName())
        .description(p.getDescription())
        .active(p.isActive())
        .weeklyTargetHoursOverride(p.getWeeklyTargetHoursOverride())
        .build();
  }

  private WeeklyTargetConfigDto toConfigDto(WeeklyTargetConfig c) {
    return WeeklyTargetConfigDto.builder()
        .id(c.getId())
        .targetHours(c.getTargetHours())
        .dailyMaxHours(c.getDailyMaxHours())
        .warnOnExceed(c.isWarnOnExceed())
        .build();
  }
}
