/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.application.dto;

import com.imputar.timetracking.domain.model.TimeEntryStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import lombok.Data;

@Data
public class BulkApprovalRequest {
  @NotEmpty private List<UUID> entryIds;
  @NotNull private TimeEntryStatus status;
  private String reason;
}
