package com.imputar.reporting.application;

import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportApplicationService {

    private final TimeEntryRepository timeEntryRepository;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final AuditEventRepository auditEventRepository;
    private final AuditApplicationService auditApplicationService;

    public byte[] generateXlsxReport(LocalDate from, LocalDate to, Map<String, Boolean> sections,
                                     UUID requesterId, String ipAddress) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);
            DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
            var userMap = userRepository.findAll().stream()
                    .collect(Collectors.toMap(u -> u.getId().toString(),
                            u -> u.getFullName() + " (" + u.getEmployeeNumber() + ")"));
            var projectMap = projectRepository.findAll().stream()
                    .collect(Collectors.toMap(p -> p.getId().toString(),
                            p -> p.getName() + " (" + p.getCode() + ")"));

            // Sheet 1: Imputaciones
            if (sections.getOrDefault("imputaciones", true)) {
                Sheet sheet = workbook.createSheet("Imputaciones");
                List<TimeEntry> entries = timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to);

                String[] headers = {"Empleado", "N° Empleado", "Proyecto", "Fecha", "Horas", "Notas"};
                createHeaderRow(sheet, headers, headerStyle);
                int rowIdx = 1;
                for (TimeEntry e : entries) {
                    Row row = sheet.createRow(rowIdx++);
                    String userInfo = userMap.getOrDefault(e.getUserId().toString(), e.getUserId().toString());
                    String[] parts = userInfo.split(" \\(");
                    row.createCell(0).setCellValue(parts[0]);
                    row.createCell(1).setCellValue(parts.length > 1 ? parts[1].replace(")", "") : "");
                    row.createCell(2).setCellValue(projectMap.getOrDefault(e.getProjectId().toString(), e.getProjectId().toString()));
                    row.createCell(3).setCellValue(e.getEntryDate().format(dateFmt));
                    row.createCell(4).setCellValue(e.getHours().doubleValue());
                    row.createCell(5).setCellValue(e.getNotes() != null ? e.getNotes() : "");
                }
                autoSizeColumns(sheet, headers.length);
            }

            // Sheet 2: Usuarios
            if (sections.getOrDefault("usuarios", true)) {
                Sheet sheet = workbook.createSheet("Usuarios");
                String[] headers = {"N° Empleado", "Nombre", "Email", "Rol", "Estado"};
                createHeaderRow(sheet, headers, headerStyle);
                int rowIdx = 1;
                for (var user : userRepository.findAll()) {
                    Row row = sheet.createRow(rowIdx++);
                    row.createCell(0).setCellValue(user.getEmployeeNumber());
                    row.createCell(1).setCellValue(user.getFullName());
                    row.createCell(2).setCellValue(user.getEmail());
                    row.createCell(3).setCellValue(user.getSystemRole().name());
                    row.createCell(4).setCellValue(user.isActive() ? "Activo" : "Inactivo");
                }
                autoSizeColumns(sheet, headers.length);
            }

            // Sheet 3: Proyectos
            if (sections.getOrDefault("proyectos", true)) {
                Sheet sheet = workbook.createSheet("Proyectos");
                String[] headers = {"Codigo", "Nombre", "Descripcion", "Horas Sem. Override", "Estado"};
                createHeaderRow(sheet, headers, headerStyle);
                int rowIdx = 1;
                for (var p : projectRepository.findAll()) {
                    Row row = sheet.createRow(rowIdx++);
                    row.createCell(0).setCellValue(p.getCode());
                    row.createCell(1).setCellValue(p.getName());
                    row.createCell(2).setCellValue(p.getDescription() != null ? p.getDescription() : "");
                    row.createCell(3).setCellValue(p.getWeeklyTargetHoursOverride() != null
                            ? p.getWeeklyTargetHoursOverride().doubleValue() : 0.0);
                    row.createCell(4).setCellValue(p.isActive() ? "Activo" : "Inactivo");
                }
                autoSizeColumns(sheet, headers.length);
            }

            // Sheet 4: Auditoria
            if (sections.getOrDefault("auditoria", false)) {
                Sheet sheet = workbook.createSheet("Auditoria");
                List<AuditEvent> events = auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                        from.atStartOfDay().atOffset(java.time.ZoneOffset.UTC),
                        to.plusDays(1).atStartOfDay().atOffset(java.time.ZoneOffset.UTC));
                String[] headers = {"Fecha", "Tipo Evento", "Usuario", "N° Empleado", "Target", "Valor Anterior", "Valor Nuevo", "IP", "Descripcion"};
                createHeaderRow(sheet, headers, headerStyle);
                int rowIdx = 1;
                for (AuditEvent e : events) {
                    Row row = sheet.createRow(rowIdx++);
                    row.createCell(0).setCellValue(e.getCreatedAt().format(dtFmt));
                    row.createCell(1).setCellValue(e.getEventType());
                    row.createCell(2).setCellValue(e.getUserId() != null ? e.getUserId().toString() : "");
                    row.createCell(3).setCellValue(e.getEmployeeNumber() != null ? e.getEmployeeNumber() : "");
                    row.createCell(4).setCellValue(e.getTargetId() != null ? e.getTargetType() + ":" + e.getTargetId() : "");
                    row.createCell(5).setCellValue(e.getOldValue() != null ? e.getOldValue() : "");
                    row.createCell(6).setCellValue(e.getNewValue() != null ? e.getNewValue() : "");
                    row.createCell(7).setCellValue(e.getIpAddress() != null ? e.getIpAddress() : "");
                    row.createCell(8).setCellValue(e.getDescription() != null ? e.getDescription() : "");
                }
                autoSizeColumns(sheet, headers.length);
            }

            logExport(from, to, "xlsx", requesterId, ipAddress);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    public byte[] generatePdfReport(LocalDate from, LocalDate to, Map<String, Boolean> sections,
                                    UUID requesterId, String ipAddress) throws IOException {
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        var userMap = userRepository.findAll().stream()
                .collect(Collectors.toMap(u -> u.getId().toString(),
                        u -> u.getFullName() + " (" + u.getEmployeeNumber() + ")"));
        var projectMap = projectRepository.findAll().stream()
                .collect(Collectors.toMap(p -> p.getId().toString(),
                        p -> p.getName() + " (" + p.getCode() + ")"));

        List<String> lines = new ArrayList<>();
        lines.add("Informe de plataforma");
        lines.add("Rango: " + from.format(dateFmt) + " - " + to.format(dateFmt));
        lines.add(" ");

        if (sections.getOrDefault("imputaciones", true)) {
            lines.add("== Imputaciones ==");
            lines.add("Empleado | Nro Empleado | Proyecto | Fecha | Horas | Notas");
            for (TimeEntry e : timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to)) {
                String userInfo = userMap.getOrDefault(e.getUserId().toString(), e.getUserId().toString());
                String[] parts = userInfo.split(" \\(");
                String employeeName = parts[0];
                String employeeNumber = parts.length > 1 ? parts[1].replace(")", "") : "";
                lines.add(employeeName + " | " + employeeNumber + " | "
                        + projectMap.getOrDefault(e.getProjectId().toString(), e.getProjectId().toString()) + " | "
                        + e.getEntryDate().format(dateFmt) + " | "
                        + e.getHours() + " | "
                        + (e.getNotes() != null ? e.getNotes() : ""));
            }
            lines.add(" ");
        }

        if (sections.getOrDefault("usuarios", true)) {
            lines.add("== Usuarios ==");
            lines.add("Nro Empleado | Nombre | Email | Rol | Estado");
            for (var user : userRepository.findAll()) {
                lines.add(user.getEmployeeNumber() + " | " + user.getFullName() + " | " + user.getEmail() + " | "
                        + user.getSystemRole().name() + " | " + (user.isActive() ? "Activo" : "Inactivo"));
            }
            lines.add(" ");
        }

        if (sections.getOrDefault("proyectos", true)) {
            lines.add("== Proyectos ==");
            lines.add("Codigo | Nombre | Descripcion | Horas Sem. Override | Estado");
            for (var p : projectRepository.findAll()) {
                lines.add(p.getCode() + " | " + p.getName() + " | "
                        + (p.getDescription() != null ? p.getDescription() : "") + " | "
                        + (p.getWeeklyTargetHoursOverride() != null ? p.getWeeklyTargetHoursOverride() : 0.0) + " | "
                        + (p.isActive() ? "Activo" : "Inactivo"));
            }
            lines.add(" ");
        }

        if (sections.getOrDefault("auditoria", false)) {
            lines.add("== Auditoria ==");
            lines.add("Fecha | Tipo Evento | Usuario | Nro Empleado | Target | Valor Anterior | Valor Nuevo | IP | Descripcion");
            List<AuditEvent> events = auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                    from.atStartOfDay().atOffset(java.time.ZoneOffset.UTC),
                    to.plusDays(1).atStartOfDay().atOffset(java.time.ZoneOffset.UTC));
            for (AuditEvent e : events) {
                lines.add(e.getCreatedAt().format(dtFmt) + " | " + e.getEventType() + " | "
                        + (e.getUserId() != null ? e.getUserId() : "") + " | "
                        + (e.getEmployeeNumber() != null ? e.getEmployeeNumber() : "") + " | "
                        + (e.getTargetId() != null ? e.getTargetType() + ":" + e.getTargetId() : "") + " | "
                        + (e.getOldValue() != null ? e.getOldValue() : "") + " | "
                        + (e.getNewValue() != null ? e.getNewValue() : "") + " | "
                        + (e.getIpAddress() != null ? e.getIpAddress() : "") + " | "
                        + (e.getDescription() != null ? e.getDescription() : ""));
            }
            lines.add(" ");
        }

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            PDPageContentStream contentStream = new PDPageContentStream(document, page);
            contentStream.setFont(PDType1Font.HELVETICA, 9);

            float margin = 40f;
            float y = page.getMediaBox().getHeight() - margin;
            float leading = 13f;
            contentStream.beginText();
            contentStream.newLineAtOffset(margin, y);

            for (String line : lines) {
                if (y <= margin) {
                    contentStream.endText();
                    contentStream.close();
                    page = new PDPage(PDRectangle.A4);
                    document.addPage(page);
                    contentStream = new PDPageContentStream(document, page);
                    contentStream.setFont(PDType1Font.HELVETICA, 9);
                    y = page.getMediaBox().getHeight() - margin;
                    contentStream.beginText();
                    contentStream.newLineAtOffset(margin, y);
                }

                String safeLine = line.length() > 160 ? line.substring(0, 157) + "..." : line;
                contentStream.showText(safeLine.replace("\t", " "));
                contentStream.newLineAtOffset(0, -leading);
                y -= leading;
            }

            contentStream.endText();
            contentStream.close();
            document.save(out);
            logExport(from, to, "pdf", requesterId, ipAddress);
            return out.toByteArray();
        }
    }

    private void logExport(LocalDate from, LocalDate to, String format, UUID requesterId, String ipAddress) {
        auditApplicationService.log("EXPORT_REPORT", requesterId, null,
                null, null, null, "from=" + from + ",to=" + to + ",format=" + format,
                ipAddress, "Exportacion de informe");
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
            Cell cell = row.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
    }

    private void autoSizeColumns(Sheet sheet, int count) {
        for (int i = 0; i < count; i++) sheet.autoSizeColumn(i);
    }
}

