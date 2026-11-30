/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.domain.repository;

import com.imputar.timetracking.domain.model.TimeEntry;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TimeEntryRepository
    extends JpaRepository<TimeEntry, UUID>, JpaSpecificationExecutor<TimeEntry> {
  List<TimeEntry> findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(
      UUID userId, LocalDate from, LocalDate to);

  List<TimeEntry> findByEntryDateBetweenOrderByEntryDateDesc(LocalDate from, LocalDate to);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT te FROM TimeEntry te WHERE te.id = :id")
  Optional<TimeEntry> findByIdForUpdate(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT te FROM TimeEntry te WHERE te.id IN :ids")
  List<TimeEntry> findAllByIdForUpdate(@Param("ids") List<UUID> ids);

  @Query(value = "SELECT pg_advisory_xact_lock(hashtext(:key))", nativeQuery = true)
  void lockDailyTotal(@Param("key") String key);

  @Query(
      "SELECT COALESCE(SUM(te.hours), 0) FROM TimeEntry te WHERE te.userId = :userId AND te.entryDate = :date")
  BigDecimal sumHoursByUserAndDate(@Param("userId") UUID userId, @Param("date") LocalDate date);

  @Query(
      "SELECT COALESCE(SUM(te.hours), 0) FROM TimeEntry te WHERE te.userId = :userId AND te.entryDate = :date AND te.id <> :excludeId")
  BigDecimal sumHoursByUserAndDateExcluding(
      @Param("userId") UUID userId,
      @Param("date") LocalDate date,
      @Param("excludeId") UUID excludeId);

  @Query(
      "SELECT COALESCE(SUM(te.hours), 0) FROM TimeEntry te WHERE te.userId = :userId AND te.projectId = :projectId AND te.entryDate BETWEEN :from AND :to")
  BigDecimal sumHoursByUserAndProjectAndWeek(
      @Param("userId") UUID userId,
      @Param("projectId") UUID projectId,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);

  boolean existsByUserIdAndProjectIdAndEntryDate(UUID userId, UUID projectId, LocalDate entryDate);

  boolean existsByUserIdAndProjectIdAndEntryDateAndIdNot(
      UUID userId, UUID projectId, LocalDate entryDate, UUID id);
}
