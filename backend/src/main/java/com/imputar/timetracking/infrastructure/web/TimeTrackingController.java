/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import com.imputar.timetracking.application.TimeTrackingApplicationService;
import com.imputar.timetracking.application.dto.ApprovalRequest;
import com.imputar.timetracking.application.dto.BulkApprovalRequest;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.SaveEntriesResponse;
import com.imputar.timetracking.application.dto.TimeEntryDto;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/time-entries")
@RequiredArgsConstructor
public class TimeTrackingController {
  private static final String ADMIN_ROLE = "ADMIN";

  private final TimeTrackingApplicationService service;

  @GetMapping("/my")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getMyEntries(
      @AuthenticationPrincipal AppUserDetails user,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(ApiResponse.ok(service.getMyEntries(user.getUserId(), from, to)));
  }

  @GetMapping("/team")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getTeamEntries(
      @RequestParam(required = false) List<UUID> userIds,
      @RequestParam(required = false) UUID projectId,
      @RequestParam(required = false) TimeEntryStatus status,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.getTeamEntries(userIds, projectId, status, from, to)));
  }

  @GetMapping("/all")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> getAll(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return ResponseEntity.ok(ApiResponse.ok(service.getAllEntries(from, to)));
  }

  @PostMapping
  public ResponseEntity<ApiResponse<SaveEntriesResponse>> save(
      @Valid @RequestBody SaveEntriesRequest req,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.saveEntries(user.getUserId(), req, http.getRemoteAddr())));
  }

  @PutMapping("/{id}")
  public ResponseEntity<ApiResponse<TimeEntryDto>> update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateTimeEntryRequest req,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http) {
    boolean isAdmin = ADMIN_ROLE.equals(user.getRole());
    return ResponseEntity.ok(
        ApiResponse.ok(
            service.updateEntry(id, req, user.getUserId(), isAdmin, http.getRemoteAddr())));
  }

  @PatchMapping("/{id}/approval")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<TimeEntryDto>> approve(
      @PathVariable UUID id,
      @Valid @RequestBody ApprovalRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.approveEntry(id, req, admin.getUserId(), http.getRemoteAddr())));
  }

  @PatchMapping("/approval")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<TimeEntryDto>>> approveBulk(
      @Valid @RequestBody BulkApprovalRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(service.approveEntries(req, admin.getUserId(), http.getRemoteAddr())));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<ApiResponse<Void>> delete(
      @PathVariable UUID id,
      @RequestParam(required = false) String reason,
      @AuthenticationPrincipal AppUserDetails user,
      HttpServletRequest http) {
    boolean isAdmin = ADMIN_ROLE.equals(user.getRole());
    service.deleteEntry(id, user.getUserId(), isAdmin, reason, http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Imputacion eliminada", null));
  }
}
