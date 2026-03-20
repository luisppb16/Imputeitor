/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import com.imputar.identity.application.AuthApplicationService;
import com.imputar.identity.application.dto.*;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
  private final AuthApplicationService authService;

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<LoginResponse>> login(
      @Valid @RequestBody LoginRequest req, HttpServletRequest http) {
    return ResponseEntity.ok(ApiResponse.ok(authService.login(req, http.getRemoteAddr())));
  }

  @PostMapping("/change-password")
  public ResponseEntity<ApiResponse<Void>> changePassword(
      @AuthenticationPrincipal AppUserDetails user,
      @Valid @RequestBody ChangePasswordRequest req,
      HttpServletRequest http) {
    authService.changePassword(user.getUserId(), req, http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Contrasena cambiada correctamente", null));
  }

  @PostMapping("/forgot-password")
  public ResponseEntity<ApiResponse<Void>> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest req, HttpServletRequest http) {
    authService.requestPasswordReset(req, http.getRemoteAddr());
    return ResponseEntity.ok(
        ApiResponse.ok("Si el usuario existe, se enviara un email con instrucciones", null));
  }

  @PostMapping("/reset-password")
  public ResponseEntity<ApiResponse<Void>> resetPassword(
      @Valid @RequestBody ResetPasswordRequest req, HttpServletRequest http) {
    authService.resetPassword(req, http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Contrasena restablecida correctamente", null));
  }

  @GetMapping("/me")
  public ResponseEntity<ApiResponse<UserDto>> getMe(@AuthenticationPrincipal AppUserDetails user) {
    return ResponseEntity.ok(ApiResponse.ok(authService.getMe(user.getUserId())));
  }
}
