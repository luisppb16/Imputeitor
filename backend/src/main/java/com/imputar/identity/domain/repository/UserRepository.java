package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.User;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmployeeNumber(String employeeNumber);
    Optional<User> findByEmployeeNumberAndActiveTrue(String employeeNumber);
    Optional<User> findByEmail(String email);
    boolean existsByEmployeeNumber(String employeeNumber);
    boolean existsByEmail(String email);
    long countByActiveTrueAndLastSeenAtAfter(OffsetDateTime since);

    @Modifying
    @Query("""
            update User u
               set u.lastSeenAt = :now
             where u.id = :userId
               and u.active = true
               and (u.lastSeenAt is null or u.lastSeenAt < :staleBefore)
            """)
    int touchLastSeenAt(@Param("userId") UUID userId,
                        @Param("now") OffsetDateTime now,
                        @Param("staleBefore") OffsetDateTime staleBefore);
}

