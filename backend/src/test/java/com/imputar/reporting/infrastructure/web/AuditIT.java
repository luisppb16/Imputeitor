/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.reporting.domain.model.AuditConfig;
import com.imputar.reporting.domain.repository.AuditConfigRepository;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class AuditIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";

  @Autowired private AuditEventRepository auditEventRepository;

  @Autowired private AuditConfigRepository auditConfigRepository;

  private String adminBearer;

  @BeforeEach
  void setUp() throws Exception {
    activateAdmin(ADMIN_PASSWORD);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
  }

  @AfterEach
  void tearDown() {
    AuditConfig config = auditConfigRepository.findByEventType("LOGIN").orElseThrow();
    config.setEnabled(true);
    auditConfigRepository.save(config);
  }

  @Test
  void shouldReadAndUpdateAuditConfiguration() throws Exception {
    mockMvc
        .perform(get("/api/audit/config").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").isArray());

    mockMvc
        .perform(
            put("/api/audit/config")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"LOGIN\":false,\"UNKNOWN\":true,\"SAVE_TIME_ENTRY\":null}"))
        .andExpect(status().isOk());

    assertThat(auditConfigRepository.findByEventType("LOGIN").orElseThrow().isEnabled()).isFalse();
  }

  @Test
  void shouldRegisterLoginEventAndListEvents() throws Exception {
    login("000001", ADMIN_PASSWORD);
    OffsetDateTime from = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(5);
    OffsetDateTime to = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5);

    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() ->
            assertThat(auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to))
                .anyMatch(event ->
                    "LOGIN".equals(event.getEventType())
                        && "000001".equals(event.getEmployeeNumber())));

    mockMvc
        .perform(
            get("/api/audit/events")
                .param("from", from.toString())
                .param("to", to.toString())
                .param("size", "10")
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").isArray());
  }

  @Test
  void shouldNotRegisterDisabledEvents() throws Exception {
    mockMvc
        .perform(
            put("/api/audit/config")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"LOGIN\":false}"))
        .andExpect(status().isOk());

    OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC);
    login("000001", ADMIN_PASSWORD);

    await()
        .pollDelay(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(3))
        .untilAsserted(() ->
            assertThat(
                    auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
                        start, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(1)))
                .noneMatch(event -> "LOGIN".equals(event.getEventType())));
  }
}
