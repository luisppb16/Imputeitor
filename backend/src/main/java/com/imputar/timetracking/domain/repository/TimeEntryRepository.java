/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.domain.repository;

import com.imputar.timetracking.domain.model.TimeEntry;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TimeEntryRepository extends JpaRepository<TimeEntry, UUID> {
  List<TimeEntry> findByUserIdAndEntryDateBetweenOrderByEntryDateDesc(
      UUID userId, LocalDate from, LocalDate to);

  List<TimeEntry> findByUserIdInAndEntryDateBetweenOrderByEntryDateDesc(
      List<UUID> userIds, LocalDate from, LocalDate to);

  List<TimeEntry> findByEntryDateBetweenOrderByEntryDateDesc(LocalDate from, LocalDate to);

  @Query(
      "SELECT COALESCE(SUM(te.hours), 0) FROM TimeEntry te WHERE te.userId = :userId AND te.entryDate = :date")
  BigDecimal sumHoursByUserAndDate(@Param("userId") UUID userId, @Param("date") LocalDate date);

  @Query(
      "SELECT COALESCE(SUM(te.hours), 0) FROM TimeEntry te WHERE te.userId = :userId AND te.entryDate BETWEEN :from AND :to")
  BigDecimal sumHoursByUserAndWeek(
      @Param("userId") UUID userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

  boolean existsByUserIdAndProjectIdAndEntryDate(UUID userId, UUID projectId, LocalDate entryDate);
}
