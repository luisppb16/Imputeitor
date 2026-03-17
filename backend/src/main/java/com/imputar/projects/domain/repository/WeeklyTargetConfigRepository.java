package com.imputar.projects.domain.repository;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
@Repository
public interface WeeklyTargetConfigRepository extends JpaRepository<WeeklyTargetConfig, UUID> {}
