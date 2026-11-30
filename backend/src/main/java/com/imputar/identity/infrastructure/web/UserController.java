/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import com.imputar.identity.application.UserApplicationService;
import com.imputar.identity.application.dto.BulkImportResult;
import com.imputar.identity.application.dto.CreateUserRequest;
import com.imputar.identity.application.dto.UpdateUserRequest;
import com.imputar.identity.application.dto.UserDto;
import com.imputar.identity.application.dto.UserStatsDto;
import com.imputar.identity.domain.service.HierarchyVisibilityService;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
  private final UserApplicationService userService;
  private final HierarchyVisibilityService visibilityService;

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<?>> listUsers(Pageable pageable) {
    return ResponseEntity.ok(ApiResponse.ok(userService.listUsers(pageable)));
  }

  @GetMapping("/all")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<UserDto>>> listAll() {
    return ResponseEntity.ok(ApiResponse.ok(userService.listAllActiveUsers()));
  }

  @GetMapping("/stats")
  public ResponseEntity<ApiResponse<UserStatsDto>> stats(
      @RequestParam(defaultValue = "5") int windowMinutes) {
    return ResponseEntity.ok(ApiResponse.ok(userService.getUserStats(windowMinutes)));
  }

  @GetMapping("/my-subordinates")
  public ResponseEntity<ApiResponse<Set<UUID>>> mySubordinates(
      @AuthenticationPrincipal AppUserDetails user) {
    return ResponseEntity.ok(
        ApiResponse.ok(visibilityService.getAllSubordinateIds(user.getUserId())));
  }

  @GetMapping("/has-subordinates")
  public ResponseEntity<ApiResponse<Boolean>> hasSubordinates(
      @AuthenticationPrincipal AppUserDetails user) {
    return ResponseEntity.ok(ApiResponse.ok(visibilityService.hasSubordinates(user.getUserId())));
  }

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<UserDto>> create(
      @Valid @RequestBody CreateUserRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(userService.createUser(req, admin.getUserId(), http.getRemoteAddr())));
  }

  @PostMapping("/{id}/reset-password")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> resetPassword(
      @PathVariable UUID id,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    userService.resetUserPassword(id, admin.getUserId(), http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Contrasena reseteada", null));
  }

  @PostMapping("/bulk-import")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<BulkImportResult>> bulkImport(
      @RequestParam("file") MultipartFile file,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http)
      throws IOException {
    return ResponseEntity.ok(
        ApiResponse.ok(
            userService.bulkImportUsers(
                file.getInputStream(), admin.getUserId(), http.getRemoteAddr())));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<UserDto>> update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateUserRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(userService.updateUser(id, req, admin.getUserId(), http.getRemoteAddr())));
  }
}
