/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.domain.repository;

import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class TimeEntrySpecifications {

  private TimeEntrySpecifications() {}

  public static Specification<TimeEntry> entryDateBetween(LocalDate from, LocalDate to) {
    return (root, query, cb) -> cb.between(root.get("entryDate"), from, to);
  }

  public static Specification<TimeEntry> userIdIn(Collection<UUID> userIds) {
    return (root, query, cb) -> root.get("userId").in(userIds);
  }

  public static Specification<TimeEntry> hasProjectId(UUID projectId) {
    return (root, query, cb) -> cb.equal(root.get("projectId"), projectId);
  }

  public static Specification<TimeEntry> hasStatus(TimeEntryStatus status) {
    return (root, query, cb) -> cb.equal(root.get("status"), status);
  }
}
