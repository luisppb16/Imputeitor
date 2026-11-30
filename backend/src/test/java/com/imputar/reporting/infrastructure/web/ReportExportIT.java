/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class ReportExportIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";

  private String adminBearer;
  private String from;
  private String to;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
    User user = createActiveUser("910951", "UserPass123", SystemRole.USER);
    Project project = createProject("PR-REPORT", "Reportes");
    createTimeEntry(user, project, LocalDate.now(), new BigDecimal("2.0"));
    from = LocalDate.now().minusDays(1).toString();
    to = LocalDate.now().plusDays(1).toString();
  }

  @Test
  void shouldExportXlsxAndPdf() throws Exception {
    MvcResult xlsx = export("xlsx");
    assertThat(xlsx.getResponse().getStatus()).isEqualTo(200);
    assertThat(xlsx.getResponse().getContentType()).contains("spreadsheetml");
    assertThat(xlsx.getResponse().getContentAsByteArray()).startsWith((byte) 'P', (byte) 'K');
    assertThat(xlsx.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains(".xlsx");

    MvcResult pdf = export("pdf");
    assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
    assertThat(pdf.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
    assertThat(pdf.getResponse().getContentAsByteArray()).startsWith((byte) '%', (byte) 'P');
    assertThat(pdf.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains(".pdf");
  }

  @Test
  void shouldFallbackToXlsxForUnknownFormatsAndAllowEmptySections() throws Exception {
    MvcResult unknown = export("csv");
    assertThat(unknown.getResponse().getStatus()).isEqualTo(200);
    assertThat(unknown.getResponse().getContentType()).contains("spreadsheetml");

    MvcResult empty =
        mockMvc
            .perform(
                post("/api/reports/export")
                    .param("from", from)
                    .param("to", to)
                    .header(HttpHeaders.AUTHORIZATION, adminBearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"imputaciones\":false,\"usuarios\":false,\"proyectos\":false,\"auditoria\":false}"))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(empty.getResponse().getContentAsByteArray()).hasSizeGreaterThan(0);
  }

  private MvcResult export(String format) throws Exception {
    return mockMvc
        .perform(
            post("/api/reports/export")
                .param("from", from)
                .param("to", to)
                .param("format", format)
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"imputaciones\":true,\"usuarios\":true,\"proyectos\":true,\"auditoria\":false}"))
        .andExpect(status().isOk())
        .andReturn();
  }
}
