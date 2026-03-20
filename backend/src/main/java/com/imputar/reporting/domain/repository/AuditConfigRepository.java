/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.domain.repository;

import com.imputar.reporting.domain.model.AuditConfig;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditConfigRepository extends JpaRepository<AuditConfig, UUID> {
  Optional<AuditConfig> findByEventType(String eventType);
}
