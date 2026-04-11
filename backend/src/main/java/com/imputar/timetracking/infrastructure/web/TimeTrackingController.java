/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import com.imputar.timetracking.application.TimeTrackingApplicationService;
import com.imputar.timetracking.application.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/time-entries")
@RequiredArgsConstructor
public class TimeTrackingController {
  private final TimeTrackingApplicationService service;

  @PostMapping
  public ResponseEntity<ApiResponse<SaveEntriesResponse>> save(
      @Valid @RequestBody SaveEntriesRequest req,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.saveEntries(user.getUserId(), req, http.getRemoteAddr())));
  }

  @GetMapping("/my")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getMyEntries(
      @AuthenticationPrincipal AppUserDetails user,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(ApiResponse.ok(service.getMyEntries(user.getUserId(), from, to)));
  }

  @GetMapping("/team")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getTeamEntries(
      @AuthenticationPrincipal AppUserDetails user,
      @RequestParam List<UUID> userIds,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    boolean isAdmin = user.getRole().equals("ADMIN");
    return ResponseEntity.ok(
        ApiResponse.ok(service.getEntriesForUsers(user.getUserId(), isAdmin, userIds, from, to)));
  }

  @GetMapping("/all")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getAll(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(ApiResponse.ok(service.getAllEntries(from, to)));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<TimeEntryDto>> update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateTimeEntryRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.updateEntry(id, req, admin.getUserId(), http.getRemoteAddr())));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> delete(
      @PathVariable UUID id,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    service.deleteEntry(id, admin.getUserId(), http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Imputacion eliminada", null));
  }
}
