/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReportApplicationServiceTest {

  @Mock private TimeEntryRepository timeEntryRepository;

  @Mock private UserRepository userRepository;

  @Mock private ProjectRepository projectRepository;

  @Mock private AuditEventRepository auditEventRepository;

  @Mock private AuditApplicationService auditApplicationService;

  @InjectMocks private ReportApplicationService service;

  private User user(
      UUID id, String employeeNumber, String firstName, String lastName, boolean active) {
    User user =
        new User(
            employeeNumber,
            employeeNumber.toLowerCase() + "@example.com",
            "hash",
            firstName,
            lastName,
            SystemRole.ADMIN);
    user.setActive(active);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  private Project project(UUID id, String code, String name, BigDecimal override, boolean active) {
    Project project = new Project(code, name, "Description");
    project.setWeeklyTargetHoursOverride(override);
    project.setActive(active);
    ReflectionTestUtils.setField(project, "id", id);
    return project;
  }

  private TimeEntry timeEntry(
      UUID userId, UUID projectId, LocalDate date, String hours, String notes) {
    return timeEntry(userId, projectId, date, hours, notes, TimeEntryStatus.PENDING, null);
  }

  private TimeEntry timeEntry(
      UUID userId,
      UUID projectId,
      LocalDate date,
      String hours,
      String notes,
      TimeEntryStatus status,
      String rejectionReason) {
    return TimeEntry.builder()
        .userId(userId)
        .projectId(projectId)
        .entryDate(date)
        .hours(new BigDecimal(hours))
        .notes(notes)
        .status(status)
        .rejectionReason(rejectionReason)
        .build();
  }

  private AuditEvent auditEvent(UUID userId) {
    AuditEvent event =
        new AuditEvent("LOGIN", userId, "EMP-1", "target", "User", "old", "new", null, null);
    event.setCreatedAt(OffsetDateTime.of(2026, 3, 15, 10, 30, 0, 0, ZoneOffset.UTC));
    return event;
  }

  private AuditEvent auditEventWithNulls() {
    AuditEvent event = new AuditEvent("LOGIN", null, null, null, null, null, null, null, null);
    event.setCreatedAt(OffsetDateTime.of(2026, 3, 16, 10, 30, 0, 0, ZoneOffset.UTC));
    return event;
  }

  @Nested
  class GenerateXlsxReport {

    @Test
    void shouldGenerateWorkbookWithSelectedSectionsAndExpectedValues() throws Exception {
      UUID requesterId = UUID.randomUUID();
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll())
          .thenReturn(List.of(user(userId, "EMP-1", "Ana", "López", true)));
      when(projectRepository.findAll())
          .thenReturn(List.of(project(projectId, "PR-1", "Project One", null, false)));
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(
              List.of(timeEntry(userId, projectId, LocalDate.of(2026, 3, 10), "7.5", null)));
      when(auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
              from.atStartOfDay().atOffset(ZoneOffset.UTC),
              to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC)))
          .thenReturn(List.of(auditEvent(userId)));

      byte[] bytes =
          service.generateXlsxReport(
              from,
              to,
              Map.of("imputaciones", true, "usuarios", true, "proyectos", true, "auditoria", true),
              requesterId,
              "127.0.0.1");

      try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
        assertThat(workbook.getSheetName(0)).isEqualTo("Imputaciones");
        assertThat(workbook.getSheet("Usuarios")).isNotNull();
        assertThat(workbook.getSheet("Proyectos")).isNotNull();
        assertThat(workbook.getSheet("Auditoria")).isNotNull();
        assertThat(workbook.getSheet("Imputaciones").getRow(1).getCell(0).getStringCellValue())
            .isEqualTo("Ana López");
        assertThat(workbook.getSheet("Imputaciones").getRow(1).getCell(1).getStringCellValue())
            .isEqualTo("EMP-1");
        assertThat(workbook.getSheet("Imputaciones").getRow(1).getCell(5).getStringCellValue())
            .isEmpty();
        assertThat(workbook.getSheet("Proyectos").getRow(1).getCell(4).getStringCellValue())
            .isEqualTo("Inactivo");
        assertThat(workbook.getSheet("Auditoria").getRow(1).getCell(7).getStringCellValue())
            .isEmpty();
      }

      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("EXPORT_REPORT")
                  .userId(requesterId)
                  .newValue("from=2026-03-01,to=2026-03-31,format=xlsx")
                  .ipAddress("127.0.0.1")
                  .description("Exportacion de informe")
                  .build());
    }

    @Test
    void shouldTreatNullSectionsAsDefaultsAndRenderEntryDetails() throws Exception {
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(
              List.of(
                  timeEntry(
                      userId,
                      projectId,
                      LocalDate.of(2026, 3, 10),
                      "7.5",
                      "note",
                      TimeEntryStatus.REJECTED,
                      "incorrect hours")));

      byte[] bytes = service.generateXlsxReport(from, to, null, UUID.randomUUID(), "127.0.0.1");

      try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
        assertThat(workbook.getSheet("Imputaciones")).isNotNull();
        assertThat(workbook.getSheet("Usuarios")).isNotNull();
        assertThat(workbook.getSheet("Proyectos")).isNotNull();
        assertThat(workbook.getSheet("Auditoria")).isNull();
        org.apache.poi.ss.usermodel.Row row = workbook.getSheet("Imputaciones").getRow(1);
        assertThat(row.getCell(0).getStringCellValue()).isEqualTo(userId.toString());
        assertThat(row.getCell(1).getStringCellValue()).isEmpty();
        assertThat(row.getCell(2).getStringCellValue()).isEqualTo(projectId.toString());
        assertThat(row.getCell(5).getStringCellValue()).isEqualTo("note");
        assertThat(row.getCell(6).getStringCellValue()).isEqualTo("REJECTED");
        assertThat(row.getCell(7).getStringCellValue()).isEqualTo("incorrect hours");
      }
    }

    @Test
    void shouldHonorExplicitNullSectionValues() throws Exception {
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(List.of());
      Map<String, Boolean> sections = new HashMap<>();
      sections.put("usuarios", null);
      sections.put("proyectos", false);

      byte[] bytes = service.generateXlsxReport(from, to, sections, UUID.randomUUID(), "127.0.0.1");

      try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
        assertThat(workbook.getSheet("Imputaciones")).isNotNull();
        assertThat(workbook.getSheet("Usuarios")).isNotNull();
        assertThat(workbook.getSheet("Proyectos")).isNull();
        assertThat(workbook.getSheet("Auditoria")).isNull();
      }
    }

    @Test
    void shouldUseDefaultSectionsAndExcludeAuditByDefault() throws Exception {
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(List.of());

      byte[] bytes = service.generateXlsxReport(from, to, Map.of(), UUID.randomUUID(), "127.0.0.1");

      try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
        assertThat(workbook.getSheet("Imputaciones")).isNotNull();
        assertThat(workbook.getSheet("Usuarios")).isNotNull();
        assertThat(workbook.getSheet("Proyectos")).isNotNull();
        assertThat(workbook.getSheet("Auditoria")).isNull();
      }
    }
  }

  @Nested
  class GeneratePdfReport {

    @Test
    void shouldGeneratePdfWithMutedMessageWhenNoSectionsAreSelected() throws Exception {
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());

      byte[] bytes =
          service.generatePdfReport(
              from,
              to,
              Map.of(
                  "imputaciones", false, "usuarios", false, "proyectos", false, "auditoria", false),
              UUID.randomUUID(),
              "127.0.0.1");

      try (PDDocument document = Loader.loadPDF(bytes)) {
        String text = new PDFTextStripper().getText(document);
        assertThat(text).contains("No hay secciones seleccionadas para exportar");
      }
    }

    @Test
    void shouldGenerateMultipagePdfWithEverySection() throws Exception {
      UUID requesterId = UUID.randomUUID();
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      Project activeProject = project(projectId, "PR-1", "Project One", new BigDecimal("35"), true);
      List<TimeEntry> entries = new ArrayList<>();
      for (int index = 0; index < 80; index++) {
        entries.add(
            timeEntry(
                userId,
                projectId,
                LocalDate.of(2026, 3, 1).plusDays(index % 20),
                "2.0",
                index % 2 == 0 ? "word ".repeat(30) + "–" : null,
                TimeEntryStatus.PENDING,
                null));
      }
      when(userRepository.findAll())
          .thenReturn(List.of(user(userId, "EMP-1", "Ana", "López", true)));
      when(projectRepository.findAll()).thenReturn(List.of(activeProject));
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(entries);
      when(auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
              from.atStartOfDay().atOffset(ZoneOffset.UTC),
              to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC)))
          .thenReturn(List.of(auditEvent(userId), auditEventWithNulls()));

      byte[] bytes =
          service.generatePdfReport(
              from,
              to,
              Map.of("imputaciones", true, "usuarios", true, "proyectos", true, "auditoria", true),
              requesterId,
              "127.0.0.1");

      try (PDDocument document = Loader.loadPDF(bytes)) {
        assertThat(document.getNumberOfPages()).isGreaterThan(1);
        String text = new PDFTextStripper().getText(document);
        assertThat(text).contains("Imputaciones", "Usuarios", "Proyectos", "Auditoria");
      }
    }

    @Test
    void shouldUseDefaultSectionsForPdfWhenSectionsAreNull() throws Exception {
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(List.of());

      byte[] bytes = service.generatePdfReport(from, to, null, UUID.randomUUID(), "127.0.0.1");

      try (PDDocument document = Loader.loadPDF(bytes)) {
        String text = new PDFTextStripper().getText(document);
        assertThat(text).contains("Imputaciones", "Usuarios", "Proyectos");
        assertThat(text).doesNotContain("Auditoria");
      }
    }

    @Test
    void shouldGeneratePdfWithFallbackIdsAndLongWrappedContent() throws Exception {
      UUID requesterId = UUID.randomUUID();
      UUID userId = UUID.randomUUID();
      UUID projectId = UUID.randomUUID();
      LocalDate from = LocalDate.of(2026, 3, 1);
      LocalDate to = LocalDate.of(2026, 3, 31);
      when(userRepository.findAll()).thenReturn(List.of());
      when(projectRepository.findAll()).thenReturn(List.of());
      when(timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to))
          .thenReturn(
              List.of(
                  timeEntry(
                      userId,
                      projectId,
                      LocalDate.of(2026, 3, 10),
                      "7.5",
                      "SUPERCALIFRAGILISTICEXPIALIDOCIOUSSUPERCALIFRAGILISTIC")));

      byte[] bytes =
          service.generatePdfReport(
              from, to, Map.of("imputaciones", true), requesterId, "127.0.0.1");

      try (PDDocument document = Loader.loadPDF(bytes)) {
        String text = new PDFTextStripper().getText(document);
        String compact = text.replaceAll("\\s+", "");
        assertThat(text).contains("Imputaciones");
        assertThat(compact).contains(userId.toString());
        assertThat(compact).contains(projectId.toString());
      }

      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("EXPORT_REPORT")
                  .userId(requesterId)
                  .newValue("from=2026-03-01,to=2026-03-31,format=pdf")
                  .ipAddress("127.0.0.1")
                  .description("Exportacion de informe")
                  .build());
    }
  }
}
