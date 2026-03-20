/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.application.dto;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class CreateProjectRequest {
  @NotBlank private String code;
  @NotBlank private String name;
  private String description;
  private BigDecimal weeklyTargetHoursOverride;
}
