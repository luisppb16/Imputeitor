/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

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
public class HierarchyLinkDto {
  private UUID id;
  private UUID superiorId;
  private String superiorName;
  private String superiorEmployeeNumber;
  private UUID subordinateId;
  private String subordinateName;
  private String subordinateEmployeeNumber;
  private OffsetDateTime createdAt;
}
