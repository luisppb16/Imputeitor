/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.dto;

import com.imputar.timetracking.domain.model.TimeEntryStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeEntryDto {
  private UUID id;
  private UUID userId;
  private UUID projectId;
  private LocalDate entryDate;
  private BigDecimal hours;
  private String notes;
  private TimeEntryStatus status;
  private String rejectionReason;
  private UUID reviewedBy;
  private OffsetDateTime reviewedAt;
  private OffsetDateTime createdAt;
  private OffsetDateTime updatedAt;
  private UUID lastModifiedBy;
}
