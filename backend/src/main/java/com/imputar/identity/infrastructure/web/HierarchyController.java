/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import com.imputar.identity.application.HierarchyApplicationService;
import com.imputar.identity.application.dto.*;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/hierarchy")
@RequiredArgsConstructor
public class HierarchyController {
  private final HierarchyApplicationService hierarchyService;

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<HierarchyLinkDto>>> getAll() {
    return ResponseEntity.ok(ApiResponse.ok(hierarchyService.getAllLinks()));
  }

  @GetMapping("/subordinates/{userId}")
  public ResponseEntity<ApiResponse<List<HierarchyLinkDto>>> getSubordinates(
      @PathVariable UUID userId, @AuthenticationPrincipal AppUserDetails currentUser) {
    if (!currentUser.getRole().equals("ADMIN") && !currentUser.getUserId().equals(userId)) {
      return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
          .body(ApiResponse.error("No tiene permisos para ver esta información"));
    }
    return ResponseEntity.ok(ApiResponse.ok(hierarchyService.getSubordinatesOf(userId)));
  }

  @GetMapping("/superiors/{userId}")
  public ResponseEntity<ApiResponse<List<HierarchyLinkDto>>> getSuperiors(
      @PathVariable UUID userId, @AuthenticationPrincipal AppUserDetails currentUser) {
    if (!currentUser.getRole().equals("ADMIN") && !currentUser.getUserId().equals(userId)) {
      return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
          .body(ApiResponse.error("No tiene permisos para ver esta información"));
    }
    return ResponseEntity.ok(ApiResponse.ok(hierarchyService.getSuperiorsOf(userId)));
  }

  @PostMapping("/links")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<HierarchyLinkDto>> createLink(
      @Valid @RequestBody CreateHierarchyLinkRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(hierarchyService.createLink(req, admin.getUserId(), http.getRemoteAddr())));
  }

  @DeleteMapping("/links/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> deleteLink(
      @PathVariable UUID id,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    hierarchyService.deleteLink(id, admin.getUserId(), http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Relacion eliminada", null));
  }
}
