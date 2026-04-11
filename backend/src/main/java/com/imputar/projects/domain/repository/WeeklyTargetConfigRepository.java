/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.domain.repository;

import com.imputar.projects.domain.model.WeeklyTargetConfig;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WeeklyTargetConfigRepository extends JpaRepository<WeeklyTargetConfig, UUID> {
  WeeklyTargetConfig findTopByOrderByIdAsc();
}
