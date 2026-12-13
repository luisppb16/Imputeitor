/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import java.awt.Color;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

@Slf4j
final class PdfPainter implements AutoCloseable {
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
  private final PDType1Font regularFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
  private final PDType1Font boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
  private final PDType1Font italicFont =
      new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);
  private PDPage page;
  private PDPageContentStream stream;
  private float y;
  private int pageNumber;

  PdfPainter(PDDocument document, LocalDate from, LocalDate to) {
    this.document = document;
    this.from = from;
    this.to = to;
  }

  void openFirstPage() throws IOException {
    newPage();
    drawTitleBlock();
  }

  @Override
  public void close() {
    if (stream != null) {
      try {
        stream.close();
      } catch (IOException e) {
        log.warn("No se pudo cerrar el flujo del PDF", e);
      }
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
    drawText("Informe de plataforma", MARGIN, y, boldFont, TITLE_FONT, BRAND);
    y -= 17f;
    drawText(
        "Periodo: " + from.format(dateFmt) + " - " + to.format(dateFmt),
        MARGIN,
        y,
        regularFont,
        SUBTITLE_FONT,
        Color.DARK_GRAY);
    y -= 13f;
    drawText("Generado automáticamente desde Imputeitor.", MARGIN, y, italicFont, 8.5f, MUTED);
    y -= 16f;
    fillRect(MARGIN, y - 2f, contentWidth(), 0.8f, BORDER);
    y -= 12f;
  }

  private void drawPageFooter() throws IOException {
    drawText(
        "Pagina " + pageNumber,
        page.getMediaBox().getWidth() - MARGIN - 45f,
        18f,
        regularFont,
        8f,
        MUTED);
  }

  void drawSectionTitle(String title) throws IOException {
    ensureSpace(26f);
    fillRect(MARGIN, y - 14f, contentWidth(), 14f, HEADER_BG);
    drawText(title, MARGIN + 6f, y - 10f, boldFont, HEADER_FONT, BRAND);
    y -= 20f;
  }

  void drawMutedText(String text) throws IOException {
    ensureSpace(16f);
    drawText(text, MARGIN, y, italicFont, 9f, MUTED);
    y -= 13f;
  }

  void addSpace(float space) {
    y -= space;
  }

  void drawTable(PdfTableSection section) throws IOException {
    String[] headers = section.headers();
    float[] widths = computeColumnWidths(section.widthRatios());
    List<String[]> rows =
        section.rows().isEmpty()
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
      drawText(headers[i], x + CELL_PADDING, y - 10f, boldFont, 8.4f, Color.DARK_GRAY);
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
      wrapped.add(wrapText(row[i], maxWidth, regularFont, FONT_SIZE));
    }
    return wrapped;
  }

  private float rowHeight(List<List<String>> wrappedRow) {
    int maxLines = wrappedRow.stream().mapToInt(List::size).max().orElse(1);
    return Math.max(14f, (maxLines * LEADING) + (CELL_PADDING * 2));
  }

  private void drawWrappedCellText(List<String> lines, float x, float rowTopY, float width)
      throws IOException {
    float textY = rowTopY - CELL_PADDING - FONT_SIZE;
    for (String line : lines) {
      drawText(line, x + CELL_PADDING, textY, regularFont, FONT_SIZE, Color.BLACK);
      textY -= LEADING;
      if (textY < BOTTOM) {
        break;
      }
    }
  }

  private List<String> wrapText(String value, float maxWidth, PDType1Font font, float fontSize)
      throws IOException {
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

  private List<String> splitLongWord(String word, float maxWidth, PDType1Font font, float fontSize)
      throws IOException {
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

  private void fillRect(float x, float y, float width, float height, Color color)
      throws IOException {
    stream.setNonStrokingColor(color);
    stream.addRect(x, y, width, height);
    stream.fill();
  }

  private void drawText(String text, float x, float y, PDType1Font font, float size, Color color)
      throws IOException {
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
    return text.replace('–', '-')
        .replace('—', '-')
        .replace("…", "...")
        .replace('\t', ' ')
        .replace('\n', ' ')
        .replace('\r', ' ');
  }
}
