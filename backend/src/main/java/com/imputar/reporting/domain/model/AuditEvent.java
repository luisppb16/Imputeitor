/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.domain.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "audit_events")
@Getter
@Setter
@NoArgsConstructor
public class AuditEvent implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "event_type", nullable = false)
  private String eventType;

  @Column(name = "user_id")
  private UUID userId;

  @Column(name = "employee_number")
  private String employeeNumber;

  @Column(name = "target_id")
  private String targetId;

  @Column(name = "target_type")
  private String targetType;

  @Column(name = "old_value", columnDefinition = "TEXT")
  private String oldValue;

  @Column(name = "new_value", columnDefinition = "TEXT")
  private String newValue;

  @Column(name = "ip_address")
  private String ipAddress;

  @Column(columnDefinition = "TEXT")
  private String description;

  @CreationTimestamp
  @Column(name = "created_at", updatable = false)
  private OffsetDateTime createdAt;

  public AuditEvent(
      String eventType,
      UUID userId,
      String employeeNumber,
      String targetId,
      String targetType,
      String oldValue,
      String newValue,
      String ipAddress,
      String description) {
    this.eventType = eventType;
    this.userId = userId;
    this.employeeNumber = employeeNumber;
    this.targetId = targetId;
    this.targetType = targetType;
    this.oldValue = oldValue;
    this.newValue = newValue;
    this.ipAddress = ipAddress;
    this.description = description;
  }
}
