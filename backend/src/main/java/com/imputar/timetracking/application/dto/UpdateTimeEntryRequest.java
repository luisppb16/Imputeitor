/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Data;

@Data
public class UpdateTimeEntryRequest {
  private UUID projectId;
  private LocalDate entryDate;

  @DecimalMin("0.01")
  private BigDecimal hours;

  private String notes;
  @NotNull private String adminReason;
}
