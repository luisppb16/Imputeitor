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

import java.awt.Color;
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

        List<PdfTableSection> tableSections = new ArrayList<>();

        if (sections.getOrDefault("imputaciones", true)) {
            List<String[]> rows = new ArrayList<>();
            for (TimeEntry e : timeEntryRepository.findByEntryDateBetweenOrderByEntryDateDesc(from, to)) {
                String userInfo = userMap.getOrDefault(e.getUserId().toString(), e.getUserId().toString());
                String[] parts = userInfo.split(" \\(");
                rows.add(new String[] {
                        parts[0],
                        parts.length > 1 ? parts[1].replace(")", "") : "",
                        projectMap.getOrDefault(e.getProjectId().toString(), e.getProjectId().toString()),
                        e.getEntryDate().format(dateFmt),
                        String.valueOf(e.getHours()),
                        e.getNotes() != null ? e.getNotes() : ""
                });
            }
            tableSections.add(new PdfTableSection(
                    "Imputaciones",
                    new String[] {"Empleado", "Nro empleado", "Proyecto", "Fecha", "Horas", "Notas"},
                    new float[] {0.18f, 0.12f, 0.24f, 0.12f, 0.08f, 0.26f},
                    rows));
        }

        if (sections.getOrDefault("usuarios", true)) {
            List<String[]> rows = userRepository.findAll().stream()
                    .map(user -> new String[] {
                            user.getEmployeeNumber(),
                            user.getFullName(),
                            user.getEmail(),
                            user.getSystemRole().name(),
                            user.isActive() ? "Activo" : "Inactivo"
                    })
                    .toList();
            tableSections.add(new PdfTableSection(
                    "Usuarios",
                    new String[] {"Nro empleado", "Nombre", "Email", "Rol", "Estado"},
                    new float[] {0.14f, 0.24f, 0.32f, 0.12f, 0.18f},
                    rows));
        }

        if (sections.getOrDefault("proyectos", true)) {
            List<String[]> rows = projectRepository.findAll().stream()
                    .map(p -> new String[] {
                            p.getCode(),
                            p.getName(),
                            p.getDescription() != null ? p.getDescription() : "",
                            p.getWeeklyTargetHoursOverride() != null ? String.valueOf(p.getWeeklyTargetHoursOverride()) : "0.0",
                            p.isActive() ? "Activo" : "Inactivo"
                    })
                    .toList();
            tableSections.add(new PdfTableSection(
                    "Proyectos",
                    new String[] {"Codigo", "Nombre", "Descripcion", "Horas sem. override", "Estado"},
                    new float[] {0.12f, 0.22f, 0.36f, 0.16f, 0.14f},
                    rows));
        }

        if (sections.getOrDefault("auditoria", false)) {
            List<AuditEvent> events = auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                    from.atStartOfDay().atOffset(java.time.ZoneOffset.UTC),
                    to.plusDays(1).atStartOfDay().atOffset(java.time.ZoneOffset.UTC));
            List<String[]> rows = new ArrayList<>();
            for (AuditEvent e : events) {
                rows.add(new String[] {
                        e.getCreatedAt().format(dtFmt),
                        e.getEventType(),
                        e.getUserId() != null ? e.getUserId().toString() : "",
                        e.getEmployeeNumber() != null ? e.getEmployeeNumber() : "",
                        e.getTargetId() != null ? e.getTargetType() + ":" + e.getTargetId() : "",
                        e.getOldValue() != null ? e.getOldValue() : "",
                        e.getNewValue() != null ? e.getNewValue() : "",
                        e.getIpAddress() != null ? e.getIpAddress() : "",
                        e.getDescription() != null ? e.getDescription() : ""
                });
            }
            tableSections.add(new PdfTableSection(
                    "Auditoria",
                    new String[] {"Fecha", "Tipo", "Usuario", "Nro empleado", "Target", "Valor anterior", "Valor nuevo", "IP", "Descripcion"},
                    new float[] {0.14f, 0.09f, 0.12f, 0.1f, 0.11f, 0.12f, 0.12f, 0.08f, 0.12f},
                    rows));
        }

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfPainter painter = new PdfPainter(document, from, to);
            painter.openFirstPage();

            for (PdfTableSection section : tableSections) {
                painter.drawSectionTitle(section.title());
                painter.drawTable(section);
                painter.addSpace(12f);
            }

            if (tableSections.isEmpty()) {
                painter.drawMutedText("No hay secciones seleccionadas para exportar.");
            }

            painter.close();
            document.save(out);
            logExport(from, to, "pdf", requesterId, ipAddress);
            return out.toByteArray();
        }
    }

    private record PdfTableSection(String title, String[] headers, float[] widthRatios, List<String[]> rows) {}

    private static final class PdfPainter {
        private static final PDRectangle PAGE_SIZE = PDRectangle.A4;
        private static final float MARGIN = 36f;
        private static final float BOTTOM = 30f;
        private static final float FONT_SIZE = 8.4f;
        private static final float HEADER_FONT = 9.1f;
        private static final float TITLE_FONT = 17f;
        private static final float SUBTITLE_FONT = 10.5f;
        private static final float LEADING = 11f;
        private static final float CELL_PADDING = 3.8f;

        private static final Color BRAND = new Color(11, 88, 151);
        private static final Color HEADER_BG = new Color(225, 239, 252);
        private static final Color ROW_ALT_BG = new Color(246, 250, 255);
        private static final Color BORDER = new Color(190, 206, 227);
        private static final Color MUTED = new Color(88, 103, 123);

        private final PDDocument document;
        private final LocalDate from;
        private final LocalDate to;
        private final DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        private PDPage page;
        private PDPageContentStream stream;
        private float y;
        private int pageNumber;

        private PdfPainter(PDDocument document, LocalDate from, LocalDate to) {
            this.document = document;
            this.from = from;
            this.to = to;
        }

        private void openFirstPage() throws IOException {
            newPage();
            drawTitleBlock();
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
            }
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            page = new PDPage(PAGE_SIZE);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGIN;
            pageNumber++;
            drawPageFooter();
        }

        private void ensureSpace(float heightNeeded) throws IOException {
            if (y - heightNeeded < BOTTOM) {
                newPage();
            }
        }

        private void drawTitleBlock() throws IOException {
            fillRect(MARGIN, y - 18f, contentWidth(), 1.7f, BRAND);
            y -= 32f;
            drawText("Informe de plataforma", MARGIN, y, PDType1Font.HELVETICA_BOLD, TITLE_FONT, BRAND);
            y -= 17f;
            drawText("Periodo: " + from.format(dateFmt) + " - " + to.format(dateFmt),
                    MARGIN, y, PDType1Font.HELVETICA, SUBTITLE_FONT, Color.DARK_GRAY);
            y -= 13f;
            drawText("Generado automáticamente desde Imputeitor.", MARGIN, y,
                    PDType1Font.HELVETICA_OBLIQUE, 8.5f, MUTED);
            y -= 16f;
            fillRect(MARGIN, y - 2f, contentWidth(), 0.8f, BORDER);
            y -= 12f;
        }

        private void drawPageFooter() throws IOException {
            drawText("Pagina " + pageNumber,
                    page.getMediaBox().getWidth() - MARGIN - 45f,
                    18f,
                    PDType1Font.HELVETICA,
                    8f,
                    MUTED);
        }

        private void drawSectionTitle(String title) throws IOException {
            ensureSpace(26f);
            fillRect(MARGIN, y - 14f, contentWidth(), 14f, HEADER_BG);
            drawText(title, MARGIN + 6f, y - 10f, PDType1Font.HELVETICA_BOLD, HEADER_FONT, BRAND);
            y -= 20f;
        }

        private void drawMutedText(String text) throws IOException {
            ensureSpace(16f);
            drawText(text, MARGIN, y, PDType1Font.HELVETICA_OBLIQUE, 9f, MUTED);
            y -= 13f;
        }

        private void addSpace(float space) {
            y -= space;
        }

        private void drawTable(PdfTableSection section) throws IOException {
            String[] headers = section.headers();
            float[] widths = computeColumnWidths(section.widthRatios());
            List<String[]> rows = section.rows().isEmpty()
                    ? List.<String[]>of(new String[] {"Sin datos para el periodo seleccionado"})
                    : section.rows();

            drawHeaderRow(headers, widths);

            boolean striped = false;
            for (String[] row : rows) {
                String[] normalized = normalizeRow(row, headers.length);
                List<List<String>> wrapped = wrapRow(normalized, widths);
                float rowHeight = rowHeight(wrapped);

                if (y - rowHeight < BOTTOM) {
                    newPage();
                    drawSectionTitle(section.title() + " (cont.)");
                    drawHeaderRow(headers, widths);
                }

                float x = MARGIN;
                if (striped) {
                    fillRect(x, y - rowHeight, contentWidth(), rowHeight, ROW_ALT_BG);
                }

                for (int i = 0; i < headers.length; i++) {
                    drawCellBorder(x, y, widths[i], rowHeight);
                    drawWrappedCellText(wrapped.get(i), x, y, widths[i]);
                    x += widths[i];
                }
                y -= rowHeight;
                striped = !striped;
            }
        }

        private void drawHeaderRow(String[] headers, float[] widths) throws IOException {
            float rowHeight = 15f;
            ensureSpace(rowHeight + 1f);
            fillRect(MARGIN, y - rowHeight, contentWidth(), rowHeight, HEADER_BG);
            float x = MARGIN;
            for (int i = 0; i < headers.length; i++) {
                drawCellBorder(x, y, widths[i], rowHeight);
                drawText(headers[i], x + CELL_PADDING, y - 10f, PDType1Font.HELVETICA_BOLD, 8.4f, Color.DARK_GRAY);
                x += widths[i];
            }
            y -= rowHeight;
        }

        private String[] normalizeRow(String[] row, int expectedColumns) {
            if (row.length == expectedColumns) {
                return row;
            }
            String[] normalized = new String[expectedColumns];
            for (int i = 0; i < expectedColumns; i++) {
                normalized[i] = i < row.length ? row[i] : "";
            }
            return normalized;
        }

        private List<List<String>> wrapRow(String[] row, float[] widths) throws IOException {
            List<List<String>> wrapped = new ArrayList<>();
            for (int i = 0; i < widths.length; i++) {
                float maxWidth = Math.max(10f, widths[i] - (CELL_PADDING * 2));
                wrapped.add(wrapText(row[i], maxWidth, PDType1Font.HELVETICA, FONT_SIZE));
            }
            return wrapped;
        }

        private float rowHeight(List<List<String>> wrappedRow) {
            int maxLines = wrappedRow.stream().mapToInt(List::size).max().orElse(1);
            return Math.max(14f, (maxLines * LEADING) + (CELL_PADDING * 2));
        }

        private void drawWrappedCellText(List<String> lines, float x, float rowTopY, float width) throws IOException {
            float textY = rowTopY - CELL_PADDING - FONT_SIZE;
            for (String line : lines) {
                drawText(line, x + CELL_PADDING, textY, PDType1Font.HELVETICA, FONT_SIZE, Color.BLACK);
                textY -= LEADING;
                if (textY < BOTTOM) {
                    break;
                }
            }
        }

        private List<String> wrapText(String value, float maxWidth, PDType1Font font, float fontSize) throws IOException {
            String safe = value == null ? "" : value.replace("\n", " ").replace("\r", " ").trim();
            if (safe.isEmpty()) {
                return List.of("");
            }

            List<String> lines = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            for (String word : safe.split("\\s+")) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (textWidth(candidate, font, fontSize) <= maxWidth) {
                    current.setLength(0);
                    current.append(candidate);
                } else {
                    if (!current.isEmpty()) {
                        lines.add(current.toString());
                    }
                    current.setLength(0);
                    if (textWidth(word, font, fontSize) <= maxWidth) {
                        current.append(word);
                    } else {
                        lines.addAll(splitLongWord(word, maxWidth, font, fontSize));
                    }
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines;
        }

        private List<String> splitLongWord(String word, float maxWidth, PDType1Font font, float fontSize) throws IOException {
            List<String> chunks = new ArrayList<>();
            StringBuilder chunk = new StringBuilder();
            for (char ch : word.toCharArray()) {
                String candidate = chunk.toString() + ch;
                if (textWidth(candidate, font, fontSize) <= maxWidth) {
                    chunk.append(ch);
                } else {
                    if (!chunk.isEmpty()) {
                        chunks.add(chunk.toString());
                    }
                    chunk.setLength(0);
                    chunk.append(ch);
                }
            }
            if (!chunk.isEmpty()) {
                chunks.add(chunk.toString());
            }
            return chunks;
        }

        private float[] computeColumnWidths(float[] ratios) {
            float width = contentWidth();
            float total = 0f;
            for (float ratio : ratios) {
                total += ratio;
            }
            float[] result = new float[ratios.length];
            for (int i = 0; i < ratios.length; i++) {
                result[i] = width * (ratios[i] / total);
            }
            return result;
        }

        private float contentWidth() {
            return page.getMediaBox().getWidth() - (MARGIN * 2);
        }

        private float textWidth(String text, PDType1Font font, float fontSize) throws IOException {
            return (font.getStringWidth(text) / 1000f) * fontSize;
        }

        private void drawCellBorder(float x, float topY, float width, float height) throws IOException {
            stream.setStrokingColor(BORDER);
            stream.addRect(x, topY - height, width, height);
            stream.stroke();
        }

        private void fillRect(float x, float y, float width, float height, Color color) throws IOException {
            stream.setNonStrokingColor(color);
            stream.addRect(x, y, width, height);
            stream.fill();
        }

        private void drawText(String text, float x, float y, PDType1Font font, float size, Color color) throws IOException {
            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, y);
            stream.showText(sanitize(text));
            stream.endText();
        }

        private String sanitize(String text) {
            if (text == null || text.isBlank()) {
                return "";
            }
            return text
                    .replace('\u2013', '-')
                    .replace('\u2014', '-')
                    .replace("\u2026", "...")
                    .replace('\t', ' ')
                    .replace('\n', ' ')
                    .replace('\r', ' ');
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

