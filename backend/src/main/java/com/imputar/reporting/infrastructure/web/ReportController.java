/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.infrastructure.web;

import com.imputar.reporting.application.ReportApplicationService;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {
  private final ReportApplicationService reportService;

  @PostMapping("/export")
  public ResponseEntity<byte[]> exportReport(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "xlsx") String format,
      @RequestBody Map<String, Boolean> sections,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http)
      throws IOException {
    String normalizedFormat = format == null ? "xlsx" : format.trim().toLowerCase(Locale.ROOT);
    boolean asPdf = normalizedFormat.equals("pdf");
    byte[] data =
        asPdf
            ? reportService.generatePdfReport(
                from, to, sections, user.getUserId(), http.getRemoteAddr())
            : reportService.generateXlsxReport(
                from, to, sections, user.getUserId(), http.getRemoteAddr());
    String filename = "informe_" + from + "_" + to + (asPdf ? ".pdf" : ".xlsx");
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(
        asPdf
            ? MediaType.APPLICATION_PDF
            : MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
    return ResponseEntity.ok().headers(headers).body(data);
  }
}
