/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.HierarchyHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HierarchyHistoryRepository extends JpaRepository<HierarchyHistory, UUID> {
  List<HierarchyHistory> findBySuperiorIdOrSubordinateIdOrderByValidFromDesc(
      UUID superiorId, UUID subordinateId);
}
