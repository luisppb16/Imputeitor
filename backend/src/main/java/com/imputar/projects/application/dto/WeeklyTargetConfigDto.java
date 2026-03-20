/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeeklyTargetConfigDto {
  private UUID id;
  private BigDecimal targetHours;
  private BigDecimal dailyMaxHours;
  private Boolean warnOnExceed;
}
