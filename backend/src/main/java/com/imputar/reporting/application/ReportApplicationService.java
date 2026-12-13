/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportApplicationService {

  private static final String ENTRIES = "imputaciones";
  private static final String USERS = "usuarios";
  private static final String PROJECTS = "proyectos";
  private static final String AUDIT = "auditoria";
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

  private final TimeEntryRepository timeEntryRepository;
  private final UserRepository userRepository;
  private final ProjectRepository projectRepository;
  private final AuditEventRepository auditEventRepository;
  private final AuditApplicationService auditApplicationService;

  private static <T> Map<UUID, T> index(List<T> items, Function<T, UUID> idExtractor) {
    return items.stream().collect(Collectors.toMap(idExtractor, Function.identity()));
  }

  private static String[] userCells(User user, UUID userId) {
    if (user == null) {
      return new String[] {userId.toString(), ""};
    }
    return new String[] {user.getFullName(), user.getEmployeeNumber()};
  }

  private static String projectLabel(Project project, UUID projectId) {
    return project != null
        ? project.getName() + " (" + project.getCode() + ")"
        : projectId.toString();
  }

  private static String activeLabel(boolean active) {
    return active ? "Activo" : "Inactivo";
  }

  private static String nullToEmpty(Object value) {
    return value != null ? value.toString() : "";
  }

  public byte[] generateXlsxReport(
      LocalDate from,
      LocalDate to,
      Map<String, Boolean> sections,
      UUID requesterId,
      String ipAddress)
      throws IOException {
    ReportLookups lookups = loadLookups();
    Map<UUID, User> usersById = index(lookups.users(), User::getId);
    Map<UUID, Project> projectsById = index(lookups.projects(), Project::getId);

    try (XSSFWorkbook workbook = new XSSFWorkbook()) {
      CellStyle headerStyle = createHeaderStyle(workbook);
      if (isSectionEnabled(sections, ENTRIES)) {
        writeEntriesSheet(workbook, headerStyle, usersById, projectsById, from, to);
      }
      if (isSectionEnabled(sections, USERS)) {
        writeUsersSheet(workbook, headerStyle, lookups.users());
      }
      if (isSectionEnabled(sections, PROJECTS)) {
        writeProjectsSheet(workbook, headerStyle, lookups.projects());
      }
      if (isSectionEnabled(sections, AUDIT)) {
        writeAuditSheet(workbook, headerStyle, from, to);
      }

      logExport(from, to, "xlsx", requesterId, ipAddress);

      ByteArrayOutputStream out = new ByteArrayOutputStream();
      workbook.write(out);
      return out.toByteArray();
    }
  }

  public byte[] generatePdfReport(
      LocalDate from,
      LocalDate to,
      Map<String, Boolean> sections,
      UUID requesterId,
      String ipAddress)
      throws IOException {
    ReportLookups lookups = loadLookups();
    Map<UUID, User> usersById = index(lookups.users(), User::getId);
    Map<UUID, Project> projectsById = index(lookups.projects(), Project::getId);

    List<PdfTableSection> tableSections = new ArrayList<>();
    if (isSectionEnabled(sections, ENTRIES)) {
      tableSections.add(entriesSection(usersById, projectsById, from, to));
    }
    if (isSectionEnabled(sections, USERS)) {
      tableSections.add(usersSection(lookups.users()));
    }
    if (isSectionEnabled(sections, PROJECTS)) {
      tableSections.add(projectsSection(lookups.projects()));
    }
    if (isSectionEnabled(sections, AUDIT)) {
      tableSections.add(auditSection(from, to));
    }

    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      try (PdfPainter painter = new PdfPainter(document, from, to)) {
        painter.openFirstPage();

        for (PdfTableSection section : tableSections) {
          painter.drawSectionTitle(section.title());
          painter.drawTable(section);
          painter.addSpace(12f);
        }

        if (tableSections.isEmpty()) {
          painter.drawMutedText("No hay secciones seleccionadas para exportar.");
        }
      }
      document.save(out);
      logExport(from, to, "pdf", requesterId, ipAddress);
      return out.toByteArray();
    }
  }

  private ReportLookups loadLookups() {
    return new ReportLookups(userRepository.findAll(), projectRepository.findAll());
  }

  private void writeEntriesSheet(
      Workbook workbook,
      CellStyle headerStyle,
      Map<UUID, User> usersById,
      Map<UUID, Project> projectsById,
      LocalDate from,
      LocalDate to) {
    Sheet sheet = workbook.createSheet("Imputaciones");
    String[] headers = {
      "Empleado", "N° Empleado", "Proyecto", "Fecha", "Horas", "Notas", "Estado", "Motivo rechazo"
    };
    createHeaderRow(sheet, headers, headerStyle);
    int rowIdx = 1;
    for (TimeEntry entry : findEntries(from, to)) {
      String[] user = userCells(usersById.get(entry.getUserId()), entry.getUserId());
      Row row = sheet.createRow(rowIdx++);
      row.createCell(0).setCellValue(user[0]);
      row.createCell(1).setCellValue(user[1]);
      row.createCell(2)
          .setCellValue(projectLabel(projectsById.get(entry.getProjectId()), entry.getProjectId()));
      row.createCell(3).setCellValue(entry.getEntryDate().format(DATE));
      row.createCell(4).setCellValue(entry.getHours().doubleValue());
      row.createCell(5).setCellValue(nullToEmpty(entry.getNotes()));
      row.createCell(6).setCellValue(entry.getStatus().name());
      row.createCell(7).setCellValue(nullToEmpty(entry.getRejectionReason()));
    }
    autoSizeColumns(sheet, headers.length);
  }

  private void writeUsersSheet(Workbook workbook, CellStyle headerStyle, List<User> users) {
    Sheet sheet = workbook.createSheet("Usuarios");
    String[] headers = {"N° Empleado", "Nombre", "Email", "Rol", "Estado"};
    createHeaderRow(sheet, headers, headerStyle);
    int rowIdx = 1;
    for (User user : users) {
      Row row = sheet.createRow(rowIdx++);
      row.createCell(0).setCellValue(user.getEmployeeNumber());
      row.createCell(1).setCellValue(user.getFullName());
      row.createCell(2).setCellValue(user.getEmail());
      row.createCell(3).setCellValue(user.getSystemRole().name());
      row.createCell(4).setCellValue(activeLabel(user.isActive()));
    }
    autoSizeColumns(sheet, headers.length);
  }

  private void writeProjectsSheet(
      Workbook workbook, CellStyle headerStyle, List<Project> projects) {
    Sheet sheet = workbook.createSheet("Proyectos");
    String[] headers = {"Codigo", "Nombre", "Descripcion", "Horas Sem. Override", "Estado"};
    createHeaderRow(sheet, headers, headerStyle);
    int rowIdx = 1;
    for (Project project : projects) {
      Row row = sheet.createRow(rowIdx++);
      row.createCell(0).setCellValue(project.getCode());
      row.createCell(1).setCellValue(project.getName());
      row.createCell(2).setCellValue(nullToEmpty(project.getDescription()));
      row.createCell(3)
          .setCellValue(
              project.getWeeklyTargetHoursOverride() != null
                  ? project.getWeeklyTargetHoursOverride().doubleValue()
                  : 0.0);
      row.createCell(4).setCellValue(activeLabel(project.isActive()));
    }
    autoSizeColumns(sheet, headers.length);
  }

  private void writeAuditSheet(
      Workbook workbook, CellStyle headerStyle, LocalDate from, LocalDate to) {
    Sheet sheet = workbook.createSheet("Auditoria");
    String[] headers = {
      "Fecha",
      "Tipo Evento",
      "Usuario",
      "N° Empleado",
      "Target",
      "Valor Anterior",
      "Valor Nuevo",
      "IP",
      "Descripcion"
    };
    createHeaderRow(sheet, headers, headerStyle);
    int rowIdx = 1;
    for (AuditEvent event : findAuditEvents(from, to)) {
      Row row = sheet.createRow(rowIdx++);
      row.createCell(0).setCellValue(event.getCreatedAt().format(DATE_TIME));
      row.createCell(1).setCellValue(event.getEventType());
      row.createCell(2).setCellValue(nullToEmpty(event.getUserId()));
      row.createCell(3).setCellValue(nullToEmpty(event.getEmployeeNumber()));
      row.createCell(4)
          .setCellValue(
              event.getTargetId() != null ? event.getTargetType() + ":" + event.getTargetId() : "");
      row.createCell(5).setCellValue(nullToEmpty(event.getOldValue()));
      row.createCell(6).setCellValue(nullToEmpty(event.getNewValue()));
      row.createCell(7).setCellValue(nullToEmpty(event.getIpAddress()));
      row.createCell(8).setCellValue(nullToEmpty(event.getDescription()));
    }
    autoSizeColumns(sheet, headers.length);
  }

  private PdfTableSection entriesSection(
      Map<UUID, User> usersById, Map<UUID, Project> projectsById, LocalDate from, LocalDate to) {
    List<String[]> rows = new ArrayList<>();
    for (TimeEntry entry : findEntries(from, to)) {
      String[] user = userCells(usersById.get(entry.getUserId()), entry.getUserId());
      rows.add(
          new String[] {
            user[0],
            user[1],
            projectLabel(projectsById.get(entry.getProjectId()), entry.getProjectId()),
            entry.getEntryDate().format(DATE),
            String.valueOf(entry.getHours()),
            nullToEmpty(entry.getNotes()),
            entry.getStatus().name(),
            nullToEmpty(entry.getRejectionReason())
          });
    }
    return new PdfTableSection(
        "Imputaciones",
        new String[] {
          "Empleado", "Nro empleado", "Proyecto", "Fecha", "Horas", "Notas", "Estado", "Motivo"
        },
        new float[] {0.16f, 0.10f, 0.20f, 0.10f, 0.07f, 0.17f, 0.10f, 0.10f},
        rows);
  }

  private PdfTableSection usersSection(List<User> users) {
    List<String[]> rows =
        users.stream()
            .map(user ->
                new String[] {
                  user.getEmployeeNumber(),
                  user.getFullName(),
                  user.getEmail(),
                  user.getSystemRole().name(),
                  activeLabel(user.isActive())
                })
            .toList();
    return new PdfTableSection(
        "Usuarios",
        new String[] {"Nro empleado", "Nombre", "Email", "Rol", "Estado"},
        new float[] {0.14f, 0.24f, 0.32f, 0.12f, 0.18f},
        rows);
  }

  private PdfTableSection projectsSection(List<Project> projects) {
    List<String[]> rows =
        projects.stream()
            .map(project ->
                new String[] {
                  project.getCode(),
                  project.getName(),
                  nullToEmpty(project.getDescription()),
                  project.getWeeklyTargetHoursOverride() != null
                      ? String.valueOf(project.getWeeklyTargetHoursOverride())
                      : "0.0",
                  activeLabel(project.isActive())
                })
            .toList();
    return new PdfTableSection(
        "Proyectos",
        new String[] {"Codigo", "Nombre", "Descripcion", "Horas sem. override", "Estado"},
        new float[] {0.12f, 0.22f, 0.36f, 0.16f, 0.14f},
        rows);
  }

  private PdfTableSection auditSection(LocalDate from, LocalDate to) {
    List<String[]> rows = new ArrayList<>();
    for (AuditEvent event : findAuditEvents(from, to)) {
      rows.add(
          new String[] {
            event.getCreatedAt().format(DATE_TIME),
            event.getEventType(),
            nullToEmpty(event.getUserId()),
            nullToEmpty(event.getEmployeeNumber()),
            event.getTargetId() != null ? event.getTargetType() + ":" + event.getTargetId() : "",
            nullToEmpty(event.getOldValue()),
            nullToEmpty(event.getNewValue()),
            nullToEmpty(event.getIpAddress()),
            nullToEmpty(event.getDescription())
          });
    }
    return new PdfTableSection(
        "Auditoria",
        new String[] {
          "Fecha",
          "Tipo",
          "Usuario",
          "Nro empleado",
          "Target",
          "Valor anterior",
          "Valor nuevo",
          "IP",
          "Descripcion"
        },
        new float[] {0.14f, 0.09f, 0.12f, 0.1f, 0.11f, 0.12f, 0.12f, 0.08f, 0.12f},
        rows);
  }

  private List<TimeEntry> findEntries(LocalDate from, LocalDate to) {
    return timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to);
  }

  private List<AuditEvent> findAuditEvents(LocalDate from, LocalDate to) {
    return auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
        from.atStartOfDay().atOffset(ZoneOffset.UTC),
        to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC));
  }

  private void logExport(
      LocalDate from, LocalDate to, String format, UUID requesterId, String ipAddress) {
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("EXPORT_REPORT")
            .userId(requesterId)
            .newValue("from=" + from + ",to=" + to + ",format=" + format)
            .ipAddress(ipAddress)
            .description("Exportacion de informe")
            .build());
  }

  private CellStyle createHeaderStyle(Workbook workbook) {
    CellStyle style = workbook.createCellStyle();
    Font font = workbook.createFont();
    font.setBold(true);
    style.setFont(font);
    style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
    style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
    return style;
  }

  private void createHeaderRow(Sheet sheet, String[] headers, CellStyle style) {
    Row row = sheet.createRow(0);
    for (int i = 0; i < headers.length; i++) {
      org.apache.poi.ss.usermodel.Cell cell = row.createCell(i);
      cell.setCellValue(headers[i]);
      cell.setCellStyle(style);
    }
  }

  private boolean isSectionEnabled(Map<String, Boolean> sections, String key) {
    boolean defaultEnabled = !AUDIT.equals(key);
    if (sections == null) {
      return defaultEnabled;
    }
    Boolean enabled = sections.get(key);
    return enabled != null ? enabled : defaultEnabled;
  }

  private void autoSizeColumns(Sheet sheet, int count) {
    for (int i = 0; i < count; i++) {
      sheet.autoSizeColumn(i);
    }
  }

  private record ReportLookups(List<User> users, List<Project> projects) {}
}
