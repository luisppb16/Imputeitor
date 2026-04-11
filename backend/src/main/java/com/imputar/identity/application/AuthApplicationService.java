/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import com.imputar.identity.application.dto.*;
import com.imputar.identity.domain.model.*;
import com.imputar.identity.domain.repository.*;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.security.JwtTokenProvider;
import jakarta.persistence.EntityNotFoundException;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthApplicationService {

  private final AuthenticationManager authenticationManager;
  private final JwtTokenProvider jwtTokenProvider;
  private final UserRepository userRepository;
  private final PasswordResetTokenRepository passwordResetTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final EmailApplicationService emailApplicationService;
  private final AuditApplicationService auditApplicationService;

  @Value("${app.password-reset.expiration-hours:24}")
  private int resetTokenExpirationHours;

  public static UserDto toDto(User user) {
    return UserDto.builder()
        .id(user.getId())
        .employeeNumber(user.getEmployeeNumber())
        .email(user.getEmail())
        .firstName(user.getFirstName())
        .lastName(user.getLastName())
        .fullName(user.getFullName())
        .systemRole(user.getSystemRole().name())
        .firstLogin(user.isFirstLogin())
        .active(user.isActive())
        .build();
  }

  @Transactional
  public LoginResponse login(LoginRequest request, String ipAddress) {
    Authentication auth =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.getEmployeeNumber(), request.getPassword()));

    AppUserDetails userDetails = (AppUserDetails) auth.getPrincipal();
    String token =
        jwtTokenProvider.generateToken(
            userDetails.getUserId(), userDetails.getEmployeeNumber(), userDetails.getRole());

    User user =
        userRepository
            .findById(userDetails.getUserId())
            .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado"));

    user.setLastSeenAt(OffsetDateTime.now());
    userRepository.save(user);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("LOGIN")
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Login exitoso")
            .build());

    return LoginResponse.builder()
        .token(token)
        .firstLogin(user.isFirstLogin())
        .user(toDto(user))
        .build();
  }

  @Transactional
  public void changePassword(UUID userId, ChangePasswordRequest request, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado"));

    if (!user.isFirstLogin()) {
      if (request.getCurrentPassword() == null
          || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
        throw new IllegalArgumentException("La contraseña actual es incorrecta");
      }
    }

    user.changePassword(passwordEncoder.encode(request.getNewPassword()));
    user.setFirstLogin(false);
    userRepository.save(user);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("PASSWORD_CHANGE")
            .userId(userId)
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Contraseña cambiada")
            .build());
  }

  @Transactional
  public void requestPasswordReset(ForgotPasswordRequest request, String ipAddress) {
    userRepository
        .findByEmployeeNumber(request.getEmployeeNumber())
        .ifPresent(
            user -> {
              passwordResetTokenRepository.deleteByUserId(user.getId());
              String token = UUID.randomUUID().toString();
              OffsetDateTime expiry = OffsetDateTime.now().plusHours(resetTokenExpirationHours);
              passwordResetTokenRepository.save(new PasswordResetToken(user, token, expiry));
              emailApplicationService.sendPasswordResetEmail(
                  user.getEmail(), token, user.getFullName());
              auditApplicationService.log(
                  AuditLogEntry.builder()
                      .eventType("RESET_PASSWORD_REQUEST")
                      .userId(user.getId())
                      .employeeNumber(user.getEmployeeNumber())
                      .ipAddress(ipAddress)
                      .description("Solicitud de reset de contraseña")
                      .build());
            });
  }

  @Transactional
  public void resetPassword(ResetPasswordRequest request, String ipAddress) {
    PasswordResetToken resetToken =
        passwordResetTokenRepository
            .findByTokenAndUsedFalse(request.getToken())
            .orElseThrow(() -> new IllegalArgumentException("Token inválido o ya utilizado"));

    if (resetToken.isExpired()) {
      throw new IllegalArgumentException("El token ha expirado");
    }

    User user = resetToken.getUser();
    user.changePassword(passwordEncoder.encode(request.getNewPassword()));
    user.setFirstLogin(false);
    userRepository.save(user);

    resetToken.setUsed(true);
    passwordResetTokenRepository.save(resetToken);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("RESET_PASSWORD_COMPLETE")
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Reset de contraseña completado")
            .build());
  }

  public UserDto getMe(UUID userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado"));
    return toDto(user);
  }
}
