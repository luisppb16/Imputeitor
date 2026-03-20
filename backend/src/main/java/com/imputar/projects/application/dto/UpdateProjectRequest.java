/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application.dto;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class UpdateProjectRequest {
  private String name;
  private String description;
  private Boolean active;
  private BigDecimal weeklyTargetHoursOverride;
}
