/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.infrastructure.web;

import com.imputar.identity.domain.service.HierarchyVisibilityService;
import com.imputar.reporting.application.ReportApplicationService;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
  private final ReportApplicationService reportService;
  private final HierarchyVisibilityService visibilityService;

  @PostMapping("/export")
  public ResponseEntity<byte[]> exportReport(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "xlsx") String format,
      @RequestBody Map<String, Boolean> sections,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http)
      throws Exception {
    boolean isAdmin = user.getRole().equals("ADMIN");
    boolean hasSubordinates = visibilityService.hasSubordinates(user.getUserId());
    if (!isAdmin && !hasSubordinates) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }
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
