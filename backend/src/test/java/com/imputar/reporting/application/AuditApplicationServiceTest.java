/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.reporting.domain.model.AuditConfig;
import com.imputar.reporting.domain.repository.AuditConfigRepository;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class AuditApplicationServiceTest {

  @Mock private AuditEventRepository auditEventRepository;

  @Mock private AuditConfigRepository auditConfigRepository;

  @InjectMocks private AuditApplicationService service;

  @Nested
  class Log {

    @Test
    void shouldSaveEventWhenConfigIsMissingBecauseItDefaultsToEnabled() {
      when(auditConfigRepository.findByEventType("LOGIN")).thenReturn(Optional.empty());

      service.log(
          AuditLogEntry.builder()
              .eventType("LOGIN")
              .userId(UUID.randomUUID())
              .employeeNumber("EMP-1")
              .ipAddress("127.0.0.1")
              .description("desc")
              .build());

      verify(auditEventRepository).save(any());
    }

    @Test
    void shouldSkipSaveWhenAuditEventIsDisabled() {
      AuditConfig config = new AuditConfig();
      config.setEnabled(false);
      when(auditConfigRepository.findByEventType("LOGIN")).thenReturn(Optional.of(config));

      service.log(
          AuditLogEntry.builder()
              .eventType("LOGIN")
              .userId(UUID.randomUUID())
              .employeeNumber("EMP-1")
              .ipAddress("127.0.0.1")
              .description("desc")
              .build());

      verify(auditEventRepository, never()).save(any());
    }

    @Test
    void shouldSwallowExceptionsRaisedWhilePersisting() {
      when(auditConfigRepository.findByEventType("LOGIN")).thenReturn(Optional.empty());
      doThrow(new RuntimeException("boom")).when(auditEventRepository).save(any());

      service.log(
          AuditLogEntry.builder()
              .eventType("LOGIN")
              .userId(UUID.randomUUID())
              .employeeNumber("EMP-1")
              .ipAddress("127.0.0.1")
              .description("desc")
              .build());

      verify(auditEventRepository).save(any());
    }
  }

  @Nested
  class QueryOperations {

    @Test
    void shouldDelegatePagedEventSearch() {
      OffsetDateTime from = OffsetDateTime.now().minusDays(1);
      OffsetDateTime to = OffsetDateTime.now();
      when(auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(
              from, to, PageRequest.of(0, 5)))
          .thenReturn(new PageImpl<>(List.of()));

      var result = service.getEvents(from, to, PageRequest.of(0, 5));

      assertThat(result.getContent()).isEmpty();
    }

    @Test
    void shouldDelegateUnpagedEventSearchForExport() {
      OffsetDateTime from = OffsetDateTime.now().minusDays(1);
      OffsetDateTime to = OffsetDateTime.now();
      when(auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to))
          .thenReturn(List.of());

      var result = service.getEventsForExport(from, to);

      assertThat(result).isEmpty();
    }

    @Test
    void shouldUpdateOnlyExistingConfigs() {
      AuditConfig login = new AuditConfig();
      login.setEventType("LOGIN");
      login.setEnabled(true);
      when(auditConfigRepository.findByEventType("LOGIN")).thenReturn(Optional.of(login));
      when(auditConfigRepository.findByEventType("UNKNOWN")).thenReturn(Optional.empty());
      when(auditConfigRepository.findAll()).thenReturn(List.of(login));

      var result = service.updateConfigs(Map.of("LOGIN", false, "UNKNOWN", true));

      assertThat(login.isEnabled()).isFalse();
      assertThat(result).containsExactly(login);
      verify(auditConfigRepository).save(login);
    }

    @Test
    void shouldIgnoreNullUpdates() {
      Map<String, Boolean> updates = new HashMap<>();
      updates.put("LOGIN", null);
      when(auditConfigRepository.findAll()).thenReturn(List.of());

      List<AuditConfig> result = service.updateConfigs(updates);

      assertThat(result).isEmpty();
      verify(auditConfigRepository, never()).findByEventType("LOGIN");
    }

    @Test
    void shouldReturnAllConfigs() {
      AuditConfig config = new AuditConfig();
      when(auditConfigRepository.findAll()).thenReturn(List.of(config));

      List<AuditConfig> result = service.getAllConfigs();

      assertThat(result).containsExactly(config);
    }
  }
}
