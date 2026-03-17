package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmployeeNumber(String employeeNumber);
    Optional<User> findByEmployeeNumberAndActiveTrue(String employeeNumber);
    Optional<User> findByEmail(String email);
    boolean existsByEmployeeNumber(String employeeNumber);
    boolean existsByEmail(String email);
}

