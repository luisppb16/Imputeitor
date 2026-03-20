/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.domain.repository;

import com.imputar.reporting.domain.model.AuditEvent;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditEventRepository
    extends JpaRepository<AuditEvent, UUID>, JpaSpecificationExecutor<AuditEvent> {
  Page<AuditEvent> findByCreatedAtBetweenOrderByCreatedAtDesc(
      OffsetDateTime from, OffsetDateTime to, Pageable pageable);

  List<AuditEvent> findByCreatedAtBetweenOrderByCreatedAtDesc(
      OffsetDateTime from, OffsetDateTime to);

  Page<AuditEvent> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

  Page<AuditEvent> findByEventTypeOrderByCreatedAtDesc(String eventType, Pageable pageable);
}
