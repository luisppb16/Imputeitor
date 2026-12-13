/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.persistence.EntityNotFoundException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectApplicationServiceTest {

  @Mock private ProjectRepository projectRepository;

  @Mock private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  @Mock private AuditApplicationService auditApplicationService;

  @InjectMocks private ProjectApplicationService service;

  private CreateProjectRequest createProjectRequest() {
    CreateProjectRequest request = new CreateProjectRequest();
    request.setCode("PR-1");
    request.setName("Project One");
    request.setDescription("Important project");
    request.setWeeklyTargetHoursOverride(new BigDecimal("35.5"));
    return request;
  }

  private Project project(String code, String name) {
    return new Project(code, name, "Description");
  }

  private InputStream inputStream(String content) {
    return new java.io.ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
  }

  @Nested
  class ListActiveProjects {

    @Test
    void shouldMapActiveProjectsToDtos() {
      when(projectRepository.findByActiveTrueOrderByNameAsc())
          .thenReturn(List.of(project("PR-1", "Project One")));

      var result = service.listActiveProjects();

      assertThat(result)
          .singleElement()
          .satisfies(dto -> {
            assertThat(dto.getCode()).isEqualTo("PR-1");
            assertThat(dto.getName()).isEqualTo("Project One");
          });
    }

    @Test
    void shouldMapAllProjectsToDtos() {
      when(projectRepository.findAll())
          .thenReturn(List.of(project("PR-1", "One"), project("PR-2", "Two")));

      List<ProjectDto> result = service.listAllProjects();

      assertThat(result).hasSize(2);
      assertThat(result).extracting(ProjectDto::getCode).containsExactly("PR-1", "PR-2");
    }
  }

  @Nested
  class CreateProject {

    @Test
    void shouldThrowWhenProjectCodeAlreadyExists() {
      CreateProjectRequest request = createProjectRequest();
      when(projectRepository.existsByCode("PR-1")).thenReturn(true);

      assertThatThrownBy(() -> service.createProject(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Ya existe un proyecto con el código: PR-1");
    }

    @Test
    void shouldCreateProjectAndAuditIt() {
      UUID createdBy = UUID.randomUUID();
      CreateProjectRequest request = createProjectRequest();
      when(projectRepository.existsByCode("PR-1")).thenReturn(false);
      when(projectRepository.save(any(Project.class)))
          .thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
            return project;
          });

      var result = service.createProject(request, createdBy, "127.0.0.1");

      assertThat(result.getCode()).isEqualTo("PR-1");
      assertThat(result.getWeeklyTargetHoursOverride()).isEqualByComparingTo("35.5");
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("CREATE_PROJECT");
      assertThat(entry.userId()).isEqualTo(createdBy);
      assertThat(entry.targetType()).isEqualTo("Project");
      assertThat(entry.newValue()).isEqualTo("PR-1");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Proyecto creado");
    }

    @Test
    void shouldCreateProjectWithoutWeeklyTargetOverride() {
      CreateProjectRequest request = createProjectRequest();
      request.setWeeklyTargetHoursOverride(null);
      when(projectRepository.existsByCode("PR-1")).thenReturn(false);
      when(projectRepository.save(any(Project.class)))
          .thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
            return project;
          });

      ProjectDto result = service.createProject(request, UUID.randomUUID(), "127.0.0.1");

      assertThat(result.getWeeklyTargetHoursOverride()).isNull();
    }
  }

  @Nested
  class UpdateProject {

    @Test
    void shouldThrowWhenProjectDoesNotExist() {
      UUID projectId = UUID.randomUUID();
      when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

      assertThatThrownBy(() ->
              service.updateProject(
                  projectId, new UpdateProjectRequest(), UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Proyecto no encontrado: " + projectId);
    }

    @Test
    void shouldUpdateOnlyProvidedFields() {
      UUID projectId = UUID.randomUUID();
      Project project = project("PR-1", "Project One");
      ReflectionTestUtils.setField(project, "id", projectId);
      UpdateProjectRequest request = new UpdateProjectRequest();
      request.setName("Updated");
      request.setDescription("New description");
      request.setActive(false);
      request.setWeeklyTargetHoursOverride(new BigDecimal("41.0"));
      when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
      when(projectRepository.save(project)).thenReturn(project);

      var result = service.updateProject(projectId, request, UUID.randomUUID(), "127.0.0.1");

      assertThat(result.getName()).isEqualTo("Updated");
      assertThat(result.getDescription()).isEqualTo("New description");
      assertThat(result.isActive()).isFalse();
      assertThat(result.getWeeklyTargetHoursOverride()).isEqualByComparingTo("41.0");
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("UPDATE_PROJECT");
      assertThat(entry.targetId()).isEqualTo(projectId.toString());
      assertThat(entry.targetType()).isEqualTo("Project");
      assertThat(entry.oldValue()).isEqualTo("PR-1");
      assertThat(entry.newValue()).isEqualTo("Updated");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Proyecto actualizado");
    }

    @Test
    void shouldNotUpdateFieldsWhenNullProvided() {
      UUID projectId = UUID.randomUUID();
      Project project = project("PR-1", "Original Name");
      project.setDescription("Original Desc");
      project.setActive(true);
      ReflectionTestUtils.setField(project, "id", projectId);

      UpdateProjectRequest request = new UpdateProjectRequest();
      request.setName(null);
      request.setDescription(null);
      request.setActive(null);
      request.setWeeklyTargetHoursOverride(null);

      when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
      when(projectRepository.save(project)).thenReturn(project);

      var result = service.updateProject(projectId, request, UUID.randomUUID(), "127.0.0.1");

      assertThat(result.getName()).isEqualTo("Original Name");
      assertThat(result.getDescription()).isEqualTo("Original Desc");
      assertThat(result.isActive()).isTrue();
      assertThat(result.getWeeklyTargetHoursOverride()).isNull();
    }
  }

  @Nested
  class BulkImportProjects {

    @Test
    void shouldCreateUpdateAndCountFailures() {
      UUID importedBy = UUID.randomUUID();
      Project existing = project("PR-1", "Original");
      when(projectRepository.findByCode("PR-1")).thenReturn(Optional.of(existing));
      when(projectRepository.findByCode("PR-2")).thenReturn(Optional.empty());
      when(projectRepository.save(any(Project.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      String csv =
          String.join(
              "\n",
              "code,name,description,override",
              "PR-1,Updated,Updated description,",
              "PR-2,Created,Description,32.5",
              "BROKEN");

      var response = service.bulkImportProjects(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(response.isSuccess()).isTrue();
      assertThat(response.getData()).isEqualTo(2);
      assertThat(response.getMessage()).contains("1 creados, 1 actualizados, 1 fallidos");
      assertThat(existing.getName()).isEqualTo("Updated");
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("IMPORT_PROJECTS_CSV")
                  .userId(importedBy)
                  .newValue("creados=1,actualizados=1,fallidos=1")
                  .ipAddress("127.0.0.1")
                  .description("Importación masiva de proyectos CSV")
                  .build());
    }

    @Test
    void shouldSkipLinesWithInsufficientColumns() {
      UUID importedBy = UUID.randomUUID();
      String csv = String.join("\n", "code,name,description,override", "PR-ONLY");

      var response = service.bulkImportProjects(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(response.isSuccess()).isTrue();
      assertThat(response.getData()).isEqualTo(0);
      assertThat(response.getMessage()).contains("0 creados, 0 actualizados, 1 fallidos");
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("IMPORT_PROJECTS_CSV")
                  .userId(importedBy)
                  .newValue("creados=0,actualizados=0,fallidos=1")
                  .ipAddress("127.0.0.1")
                  .description("Importación masiva de proyectos CSV")
                  .build());
    }

    @Test
    void shouldUpdateProjectIgnoringNullOrBlankColumns() {
      UUID importedBy = UUID.randomUUID();
      Project existing = project("PR-1", "Original Name");
      existing.setDescription("Original Desc");
      when(projectRepository.findByCode("PR-1")).thenReturn(Optional.of(existing));
      when(projectRepository.save(any(Project.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      // line with only one column, line length 2
      String csv = String.join("\n", "code,name", "PR-1,New Name");

      var response = service.bulkImportProjects(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(response.isSuccess()).isTrue();
      assertThat(existing.getName()).isEqualTo("New Name");
      assertThat(existing.getDescription()).isEqualTo("Original Desc");
    }

    @Test
    void shouldWrapCsvReadErrors() {
      InputStream nullStream = null;

      assertThatThrownBy(
              () -> service.bulkImportProjects(nullStream, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Error al leer el CSV");
    }

    @Test
    void shouldCountFailuresAndHandleOverrideBranches() {
      UUID importedBy = UUID.randomUUID();
      when(projectRepository.findByCode("PR-3")).thenReturn(Optional.empty());
      when(projectRepository.findByCode("PR-4")).thenReturn(Optional.empty());
      when(projectRepository.findByCode("PR-5")).thenReturn(Optional.empty());
      when(projectRepository.save(any(Project.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      String csv =
          String.join(
              "\n",
              "code,name,description,override",
              "PR-3,Invalid,Description,not-a-number",
              "PR-4,Blank,Description,",
              "PR-5,NoOverride,Description");

      ApiResponse<Integer> response =
          service.bulkImportProjects(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(response.isSuccess()).isTrue();
      assertThat(response.getData()).isEqualTo(2);
      assertThat(response.getMessage()).contains("2 creados, 0 actualizados, 1 fallidos");
    }
  }

  @Nested
  class WeeklyTargetConfigOperations {

    @Test
    void shouldThrowWhenWeeklyTargetConfigIsMissing() {
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(null);

      assertThatThrownBy(() -> service.getWeeklyTargetConfig())
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Configuración no encontrada");
    }

    @Test
    void shouldReturnWeeklyTargetConfig() {
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      config.setTargetHours(new BigDecimal("40.0"));
      config.setDailyMaxHours(new BigDecimal("8.0"));
      config.setWarnOnExceed(true);
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);

      WeeklyTargetConfigDto result = service.getWeeklyTargetConfig();

      assertThat(result.getTargetHours()).isEqualByComparingTo("40.0");
      assertThat(result.getDailyMaxHours()).isEqualByComparingTo("8.0");
      assertThat(result.getWarnOnExceed()).isTrue();
    }

    @Test
    void shouldThrowWhenUpdatingMissingWeeklyTargetConfig() {
      WeeklyTargetConfigDto request = WeeklyTargetConfigDto.builder().build();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(null);

      assertThatThrownBy(
              () -> service.updateWeeklyTargetConfig(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Configuración no encontrada");
    }

    @Test
    void shouldUpdateWeeklyTargetConfigAndAuditIt() {
      UUID updatedBy = UUID.randomUUID();
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      UUID configId = UUID.randomUUID();
      ReflectionTestUtils.setField(config, "id", configId);
      config.setTargetHours(new BigDecimal("40.0"));
      config.setDailyMaxHours(new BigDecimal("10.0"));
      config.setWarnOnExceed(true);
      WeeklyTargetConfigDto request =
          WeeklyTargetConfigDto.builder()
              .targetHours(new BigDecimal("37.5"))
              .dailyMaxHours(new BigDecimal("9.5"))
              .warnOnExceed(false)
              .build();
      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);
      when(weeklyTargetConfigRepository.save(config)).thenReturn(config);

      var result = service.updateWeeklyTargetConfig(request, updatedBy, "127.0.0.1");

      assertThat(result.getTargetHours()).isEqualByComparingTo("37.5");
      assertThat(result.getDailyMaxHours()).isEqualByComparingTo("9.5");
      assertThat(result.getWarnOnExceed()).isFalse();
      assertThat(config.getUpdatedBy()).isEqualTo(updatedBy);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("CONFIG_CHANGE")
                  .userId(updatedBy)
                  .targetId(configId.toString())
                  .targetType("WeeklyTargetConfig")
                  .oldValue("40.0/10.0")
                  .newValue("37.5/9.5")
                  .ipAddress("127.0.0.1")
                  .description("Config semanal actualizada")
                  .build());
    }

    @Test
    void shouldNotUpdateWeeklyTargetConfigFieldsWhenNullProvided() {
      UUID updatedBy = UUID.randomUUID();
      WeeklyTargetConfig config = new WeeklyTargetConfig();
      UUID configId = UUID.randomUUID();
      ReflectionTestUtils.setField(config, "id", configId);
      config.setTargetHours(new BigDecimal("40.0"));
      config.setDailyMaxHours(new BigDecimal("10.0"));
      config.setWarnOnExceed(true);

      WeeklyTargetConfigDto request =
          WeeklyTargetConfigDto.builder()
              .targetHours(null)
              .dailyMaxHours(null)
              .warnOnExceed(null)
              .build();

      when(weeklyTargetConfigRepository.findTopByOrderByIdAsc()).thenReturn(config);
      when(weeklyTargetConfigRepository.save(config)).thenReturn(config);

      var result = service.updateWeeklyTargetConfig(request, updatedBy, "127.0.0.1");

      assertThat(result.getTargetHours()).isEqualByComparingTo("40.0");
      assertThat(result.getDailyMaxHours()).isEqualByComparingTo("10.0");
      assertThat(result.getWarnOnExceed()).isTrue();
    }
  }
}
