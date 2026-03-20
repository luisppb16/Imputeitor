/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.domain.repository;

import com.imputar.projects.domain.model.Project;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {
  List<Project> findByActiveTrueOrderByNameAsc();

  Optional<Project> findByCode(String code);

  boolean existsByCode(String code);
}
