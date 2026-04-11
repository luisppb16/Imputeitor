/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.infrastructure.web;

import com.imputar.projects.application.ProjectApplicationService;
import com.imputar.projects.application.dto.*;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {
  private final ProjectApplicationService projectService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<ProjectDto>>> list() {
    return ResponseEntity.ok(ApiResponse.ok(projectService.listActiveProjects()));
  }

  @GetMapping("/all")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<ProjectDto>>> listAll() {
    return ResponseEntity.ok(ApiResponse.ok(projectService.listAllProjects()));
  }

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<ProjectDto>> create(
      @Valid @RequestBody CreateProjectRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(projectService.createProject(req, admin.getUserId(), http.getRemoteAddr())));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<ProjectDto>> update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateProjectRequest req,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            projectService.updateProject(id, req, admin.getUserId(), http.getRemoteAddr())));
  }

  @PostMapping("/bulk-import")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<?>> bulkImport(
      @RequestParam("file") MultipartFile file,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http)
      throws IOException {
    return ResponseEntity.ok(
        projectService.bulkImportProjects(
            file.getInputStream(), admin.getUserId(), http.getRemoteAddr()));
  }

  @GetMapping("/config")
  public ResponseEntity<ApiResponse<WeeklyTargetConfigDto>> getConfig() {
    return ResponseEntity.ok(ApiResponse.ok(projectService.getWeeklyTargetConfig()));
  }

  @PutMapping("/config")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<WeeklyTargetConfigDto>> updateConfig(
      @Valid @RequestBody WeeklyTargetConfigDto dto,
      @AuthenticationPrincipal AppUserDetails admin,
      HttpServletRequest http) {
    return ResponseEntity.ok(
        ApiResponse.ok(
            projectService.updateWeeklyTargetConfig(dto, admin.getUserId(), http.getRemoteAddr())));
  }
}
