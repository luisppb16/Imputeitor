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
public class EntryLine {
  @NotNull private UUID projectId;
  @NotNull private LocalDate entryDate;

  @NotNull
  @DecimalMin(value = "0.01", message = "Las horas deben ser mayores que cero")
  private BigDecimal hours;

  private String notes;
}
