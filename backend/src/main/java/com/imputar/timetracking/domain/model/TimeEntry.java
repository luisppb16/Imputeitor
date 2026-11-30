/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.domain.model;

import com.imputar.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "time_entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class TimeEntry extends BaseEntity {

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "entry_date", nullable = false)
  private LocalDate entryDate;

  @Column(nullable = false, precision = 5, scale = 2)
  private BigDecimal hours;

  @Column(columnDefinition = "TEXT")
  private String notes;

  @Column(name = "last_modified_by")
  private UUID lastModifiedBy;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  @Builder.Default
  private TimeEntryStatus status = TimeEntryStatus.PENDING;

  @Column(name = "rejection_reason", length = 500)
  private String rejectionReason;

  @Column(name = "reviewed_by")
  private UUID reviewedBy;

  @Column(name = "reviewed_at")
  private OffsetDateTime reviewedAt;

  public void update(BigDecimal hours, String notes, UUID modifiedBy) {
    this.hours = hours;
    this.notes = notes;
    this.lastModifiedBy = modifiedBy;
  }

  public void updateProject(UUID projectId) {
    this.projectId = projectId;
  }

  public void updateDate(LocalDate entryDate) {
    this.entryDate = entryDate;
  }

  public boolean isEditableByOwner() {
    return status == TimeEntryStatus.PENDING || status == TimeEntryStatus.REJECTED;
  }

  public void approve(UUID reviewerId) {
    this.status = TimeEntryStatus.APPROVED;
    this.rejectionReason = null;
    this.reviewedBy = reviewerId;
    this.reviewedAt = OffsetDateTime.now();
  }

  public void reject(UUID reviewerId, String reason) {
    this.status = TimeEntryStatus.REJECTED;
    this.rejectionReason = reason;
    this.reviewedBy = reviewerId;
    this.reviewedAt = OffsetDateTime.now();
  }

  public void close(UUID reviewerId) {
    this.status = TimeEntryStatus.CLOSED;
    this.reviewedBy = reviewerId;
    this.reviewedAt = OffsetDateTime.now();
  }

  public void resetToPending() {
    this.status = TimeEntryStatus.PENDING;
    this.rejectionReason = null;
    this.reviewedBy = null;
    this.reviewedAt = null;
  }
}
