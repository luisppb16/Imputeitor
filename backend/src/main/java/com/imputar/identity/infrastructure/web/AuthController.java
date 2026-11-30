/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import com.imputar.identity.application.AccountActivationService;
import com.imputar.identity.application.AuthApplicationService;
import com.imputar.identity.application.dto.ActivateAccountRequest;
import com.imputar.identity.application.dto.ChangePasswordRequest;
import com.imputar.identity.application.dto.ForgotPasswordRequest;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.identity.application.dto.LoginResponse;
import com.imputar.identity.application.dto.ResendActivationRequest;
import com.imputar.identity.application.dto.ResetPasswordRequest;
import com.imputar.identity.application.dto.UserDto;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
  private final AuthApplicationService authService;
  private final AccountActivationService accountActivationService;

  @GetMapping("/me")
  public ResponseEntity<ApiResponse<UserDto>> getMe(@AuthenticationPrincipal AppUserDetails user) {
    return ResponseEntity.ok(ApiResponse.ok(authService.getMe(user.getUserId())));
  }

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<LoginResponse>> login(
      @Valid @RequestBody LoginRequest req, HttpServletRequest http) {
    return ResponseEntity.ok(ApiResponse.ok(authService.login(req, http.getRemoteAddr())));
  }

  @PostMapping("/activate")
  public ResponseEntity<ApiResponse<Void>> activate(
      @Valid @RequestBody ActivateAccountRequest req, HttpServletRequest http) {
    accountActivationService.activate(req, http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Cuenta activada correctamente", null));
  }

  @PostMapping("/activation/resend")
  public ResponseEntity<ApiResponse<Void>> resendActivation(
      @Valid @RequestBody ResendActivationRequest req, HttpServletRequest http) {
    accountActivationService.resend(req, http.getRemoteAddr());
    return ResponseEntity.ok(
        ApiResponse.ok("Si la cuenta requiere activación, se enviara un email", null));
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

  @PostMapping("/change-password")
  public ResponseEntity<ApiResponse<Void>> changePassword(
      @AuthenticationPrincipal AppUserDetails user,
      @Valid @RequestBody ChangePasswordRequest req,
      HttpServletRequest http) {
    authService.changePassword(user.getUserId(), req, http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Contrasena cambiada correctamente", null));
  }

  @PostMapping("/logout")
  public ResponseEntity<ApiResponse<Void>> logout(
      @AuthenticationPrincipal AppUserDetails user, HttpServletRequest http) {
    authService.logout(user.getUserId(), http.getRemoteAddr());
    return ResponseEntity.ok(ApiResponse.ok("Sesion cerrada", null));
  }
}
