/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import java.util.UUID;
import lombok.Builder;

@Builder
public record AuditLogEntry(
    String eventType,
    UUID userId,
    String employeeNumber,
    String targetId,
    String targetType,
    String oldValue,
    String newValue,
    String ipAddress,
    String description) {}
