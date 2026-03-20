/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.HierarchyLink;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface HierarchyLinkRepository extends JpaRepository<HierarchyLink, UUID> {

  List<HierarchyLink> findBySuperiorId(UUID superiorId);

  List<HierarchyLink> findBySubordinateId(UUID subordinateId);

  Optional<HierarchyLink> findBySuperiorIdAndSubordinateId(UUID superiorId, UUID subordinateId);

  boolean existsBySuperiorIdAndSubordinateId(UUID superiorId, UUID subordinateId);

  @Query("SELECT hl FROM HierarchyLink hl JOIN FETCH hl.superior JOIN FETCH hl.subordinate")
  List<HierarchyLink> findAllWithUsers();

  @Query(
      "SELECT hl FROM HierarchyLink hl JOIN FETCH hl.subordinate WHERE hl.superior.id = :superiorId")
  List<HierarchyLink> findSubordinatesOf(@Param("superiorId") UUID superiorId);

  @Query(
      "SELECT hl FROM HierarchyLink hl JOIN FETCH hl.superior WHERE hl.subordinate.id = :subordinateId")
  List<HierarchyLink> findSuperiorsOf(@Param("subordinateId") UUID subordinateId);
}
