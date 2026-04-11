/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application.dto;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class UpdateProjectRequest {
  @Size(max = 255)
  private String name;

  private String description;
  private Boolean active;
  private BigDecimal weeklyTargetHoursOverride;
}
