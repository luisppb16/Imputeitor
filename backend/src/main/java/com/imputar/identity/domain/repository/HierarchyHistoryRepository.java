package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.HierarchyHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface HierarchyHistoryRepository extends JpaRepository<HierarchyHistory, UUID> {
    List<HierarchyHistory> findBySuperiorIdOrSubordinateIdOrderByValidFromDesc(UUID superiorId, UUID subordinateId);
}

