/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Data;

@Data
public class UpdateTimeEntryRequest {
  private UUID projectId;
  private LocalDate entryDate;
  private BigDecimal hours;
  private String notes;
  private String adminReason;
}
