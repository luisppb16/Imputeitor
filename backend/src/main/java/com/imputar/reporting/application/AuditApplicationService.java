/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import com.imputar.reporting.domain.model.AuditConfig;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.reporting.domain.repository.AuditConfigRepository;
import com.imputar.reporting.domain.repository.AuditEventRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditApplicationService {

  private final AuditEventRepository auditEventRepository;
  private final AuditConfigRepository auditConfigRepository;

  @Async
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void log(
      String eventType,
      UUID userId,
      String employeeNumber,
      String targetId,
      String targetType,
      String oldValue,
      String newValue,
      String ipAddress,
      String description) {
    try {
      boolean enabled =
          auditConfigRepository.findByEventType(eventType).map(AuditConfig::isEnabled).orElse(true);

      if (enabled) {
        auditEventRepository.save(
            new AuditEvent(
                eventType,
                userId,
                employeeNumber,
                targetId,
                targetType,
                oldValue,
                newValue,
                ipAddress,
                description));
      }
    } catch (Exception e) {
      log.error("Error al registrar evento de auditoría '{}': {}", eventType, e.getMessage());
    }
  }

  public Page<AuditEvent> getEvents(OffsetDateTime from, OffsetDateTime to, Pageable pageable) {
    return auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to, pageable);
  }

  public List<AuditEvent> getEventsForExport(OffsetDateTime from, OffsetDateTime to) {
    return auditEventRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to);
  }

  public List<AuditConfig> getAllConfigs() {
    return auditConfigRepository.findAll();
  }

  @Transactional
  public List<AuditConfig> updateConfigs(Map<String, Boolean> updates) {
    updates.forEach(
        (eventType, enabled) ->
            auditConfigRepository
                .findByEventType(eventType)
                .ifPresent(
                    config -> {
                      config.setEnabled(enabled);
                      auditConfigRepository.save(config);
                    }));
    return auditConfigRepository.findAll();
  }
}
