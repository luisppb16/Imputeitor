/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.domain.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "weekly_target_config")
@Getter
@Setter
@NoArgsConstructor
public class WeeklyTargetConfig implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "target_hours", nullable = false, precision = 5, scale = 2)
  private BigDecimal targetHours = BigDecimal.valueOf(40.0);

  @Column(name = "daily_max_hours", nullable = false, precision = 5, scale = 2)
  private BigDecimal dailyMaxHours = BigDecimal.valueOf(10.0);

  @Column(name = "warn_on_exceed", nullable = false)
  private boolean warnOnExceed = true;

  @UpdateTimestamp
  @Column(name = "updated_at")
  private OffsetDateTime updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;
}
