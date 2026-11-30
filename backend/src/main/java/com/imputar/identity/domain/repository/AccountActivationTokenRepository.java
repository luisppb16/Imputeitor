/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.repository;

import com.imputar.identity.domain.model.AccountActivationToken;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface AccountActivationTokenRepository
    extends JpaRepository<AccountActivationToken, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<AccountActivationToken> findByTokenAndUsedFalse(String token);

  Optional<AccountActivationToken> findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(UUID userId);

  @Modifying
  @Transactional
  @Query("delete from AccountActivationToken t where t.user.id = :userId")
  void deleteByUserId(@Param("userId") UUID userId);
}
