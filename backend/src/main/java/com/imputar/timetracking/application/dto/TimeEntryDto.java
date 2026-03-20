/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.*;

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
  private OffsetDateTime createdAt;
  private OffsetDateTime updatedAt;
  private UUID lastModifiedBy;
}
