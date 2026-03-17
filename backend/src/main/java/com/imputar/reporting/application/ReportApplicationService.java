package com.imputar.reporting.application;

import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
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

    public byte[] generateReport(LocalDate from, LocalDate to, Map<String, Boolean> sections,
                                  UUID requesterId, String ipAddress) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);
            DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

            // Sheet 1: Imputaciones
            if (sections.getOrDefault("imputaciones", true)) {
                Sheet sheet = workbook.createSheet("Imputaciones");
                List<TimeEntry> entries = timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to);
                var userMap = userRepository.findAll().stream()
                        .collect(Collectors.toMap(u -> u.getId().toString(),
                                u -> u.getFullName() + " (" + u.getEmployeeNumber() + ")"));
                var projectMap = projectRepository.findAll().stream()
                        .collect(Collectors.toMap(p -> p.getId().toString(),
                                p -> p.getName() + " (" + p.getCode() + ")"));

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

            auditApplicationService.log("EXPORT_REPORT", requesterId, null,
                    null, null, null, "from=" + from + ",to=" + to, ipAddress, "Exportacion de informe");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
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

