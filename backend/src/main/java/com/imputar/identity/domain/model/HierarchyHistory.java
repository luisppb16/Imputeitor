/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "hierarchy_history")
@Getter
@Setter
@NoArgsConstructor
public class HierarchyHistory implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "superior_id", nullable = false)
  private UUID superiorId;

  @Column(name = "subordinate_id", nullable = false)
  private UUID subordinateId;

  @Column(nullable = false)
  private String action;

  @Column(name = "valid_from", nullable = false)
  private OffsetDateTime validFrom = OffsetDateTime.now();

  @Column(name = "valid_to")
  private OffsetDateTime validTo;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "changed_by")
  private User changedBy;

  public HierarchyHistory(UUID superiorId, UUID subordinateId, String action, User changedBy) {
    this.superiorId = superiorId;
    this.subordinateId = subordinateId;
    this.action = action;
    this.changedBy = changedBy;
    this.validFrom = OffsetDateTime.now();
  }
}
