package com.imputar.reporting.domain.repository;
import com.imputar.reporting.domain.model.AuditConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;
@Repository
public interface AuditConfigRepository extends JpaRepository<AuditConfig, UUID> {
    Optional<AuditConfig> findByEventType(String eventType);
}
