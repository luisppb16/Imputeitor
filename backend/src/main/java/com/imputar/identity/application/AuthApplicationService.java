/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import com.imputar.identity.application.dto.ChangePasswordRequest;
import com.imputar.identity.application.dto.ForgotPasswordRequest;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.identity.application.dto.LoginResponse;
import com.imputar.identity.application.dto.ResetPasswordRequest;
import com.imputar.identity.application.dto.UserDto;
import com.imputar.identity.domain.model.PasswordResetToken;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.PasswordResetTokenRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.reporting.domain.model.AuditEventType;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.security.JwtTokenProvider;
import jakarta.persistence.EntityNotFoundException;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthApplicationService {

  private static final String USER_NOT_FOUND = "Usuario no encontrado";

  private final AuthenticationManager authenticationManager;
  private final JwtTokenProvider jwtTokenProvider;
  private final UserRepository userRepository;
  private final PasswordResetTokenRepository passwordResetTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final EmailApplicationService emailApplicationService;
  private final AuditApplicationService auditApplicationService;
  private final AccountActivationService accountActivationService;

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

    if (!(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
      throw new AuthenticationServiceException("Tipo de usuario no soportado");
    }

    User user =
        userRepository
            .findById(userDetails.getUserId())
            .orElseThrow(() -> new EntityNotFoundException(USER_NOT_FOUND));

    user.setLastSeenAt(OffsetDateTime.now());
    userRepository.save(user);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.LOGIN.name())
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Login exitoso")
            .build());

    if (user.isFirstLogin()) {
      accountActivationService.issueToken(user, ipAddress);
      return LoginResponse.builder()
          .firstLogin(true)
          .activationRequired(true)
          .user(toDto(user))
          .build();
    }

    String token =
        jwtTokenProvider.generateToken(
            userDetails.getUserId(), userDetails.getEmployeeNumber(), userDetails.getRole());

    return LoginResponse.builder()
        .token(token)
        .firstLogin(false)
        .activationRequired(false)
        .user(toDto(user))
        .build();
  }

  @Transactional
  public void changePassword(UUID userId, ChangePasswordRequest request, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException(USER_NOT_FOUND));

    if (request.getCurrentPassword() == null
        || request.getCurrentPassword().isBlank()
        || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
      throw new IllegalArgumentException("La contraseña actual es incorrecta");
    }

    user.changePassword(passwordEncoder.encode(request.getNewPassword()));
    user.setFirstLogin(false);
    userRepository.save(user);
    accountActivationService.discardTokens(userId);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.PASSWORD_CHANGE.name())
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
        .ifPresent(user -> {
          passwordResetTokenRepository.deleteByUserId(user.getId());
          String token = UUID.randomUUID().toString();
          OffsetDateTime expiry = OffsetDateTime.now().plusHours(resetTokenExpirationHours);
          passwordResetTokenRepository.save(new PasswordResetToken(user, token, expiry));
          emailApplicationService.sendPasswordResetEmail(
              user.getEmail(), token, user.getFullName());
          auditApplicationService.log(
              AuditLogEntry.builder()
                  .eventType(AuditEventType.RESET_PASSWORD_REQUEST.name())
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
    accountActivationService.discardTokens(user.getId());

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.RESET_PASSWORD_COMPLETE.name())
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
            .orElseThrow(() -> new EntityNotFoundException(USER_NOT_FOUND));
    return toDto(user);
  }

  @Transactional
  public void logout(UUID userId, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException(USER_NOT_FOUND));

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.LOGOUT.name())
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Cierre de sesion")
            .build());
  }
}
