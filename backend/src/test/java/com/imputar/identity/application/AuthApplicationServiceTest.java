/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.imputar.identity.application.dto.ChangePasswordRequest;
import com.imputar.identity.application.dto.ForgotPasswordRequest;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.identity.application.dto.ResetPasswordRequest;
import com.imputar.identity.domain.model.PasswordResetToken;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.PasswordResetTokenRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.shared.infrastructure.security.AppUserDetails;
import com.imputar.shared.infrastructure.security.JwtTokenProvider;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

  @Mock private AuthenticationManager authenticationManager;

  @Mock private JwtTokenProvider jwtTokenProvider;

  @Mock private UserRepository userRepository;

  @Mock private PasswordResetTokenRepository passwordResetTokenRepository;

  @Mock private PasswordEncoder passwordEncoder;

  @Mock private EmailApplicationService emailApplicationService;

  @Mock private AuditApplicationService auditApplicationService;

  @Mock private Authentication authentication;

  @Mock private AccountActivationService accountActivationService;

  @InjectMocks private AuthApplicationService service;

  private User user(UUID id, String employeeNumber, SystemRole role) {
    User user =
        new User(
            employeeNumber,
            employeeNumber.toLowerCase() + "@example.com",
            "hash",
            "Ana",
            "López",
            role);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  @Nested
  class Login {

    @Test
    void shouldRequireActivationInsteadOfTokenOnFirstLogin() {
      UUID userId = UUID.randomUUID();
      LoginRequest request = new LoginRequest();
      request.setEmployeeNumber("EMP-1");
      request.setPassword("secret");
      AppUserDetails userDetails =
          new AppUserDetails(
              userId,
              "EMP-1",
              "hash",
              "ADMIN",
              true,
              List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
      User user = user(userId, "EMP-1", SystemRole.ADMIN);
      when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
          .thenReturn(authentication);
      when(authentication.getPrincipal()).thenReturn(userDetails);
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));

      var result = service.login(request, "127.0.0.1");

      assertThat(result.getToken()).isNull();
      assertThat(result.isFirstLogin()).isTrue();
      assertThat(result.isActivationRequired()).isTrue();
      assertThat(result.getUser().getEmployeeNumber()).isEqualTo("EMP-1");
      assertThat(user.getLastSeenAt()).isNotNull();
      verify(accountActivationService).issueToken(user, "127.0.0.1");
      verify(jwtTokenProvider, never()).generateToken(any(), any(), any());
      verify(userRepository).save(user);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("LOGIN")
                  .userId(userId)
                  .employeeNumber("EMP-1")
                  .ipAddress("127.0.0.1")
                  .description("Login exitoso")
                  .build());
    }

    @Test
    void shouldAuthenticateGenerateTokenAndUpdateLastSeenWhenActivated() {
      UUID userId = UUID.randomUUID();
      LoginRequest request = new LoginRequest();
      request.setEmployeeNumber("EMP-1");
      request.setPassword("secret");
      AppUserDetails userDetails =
          new AppUserDetails(
              userId,
              "EMP-1",
              "hash",
              "ADMIN",
              false,
              List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
      User user = user(userId, "EMP-1", SystemRole.ADMIN);
      user.setFirstLogin(false);
      when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
          .thenReturn(authentication);
      when(authentication.getPrincipal()).thenReturn(userDetails);
      when(jwtTokenProvider.generateToken(userId, "EMP-1", "ADMIN")).thenReturn("jwt-token");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));

      var result = service.login(request, "127.0.0.1");

      assertThat(result.getToken()).isEqualTo("jwt-token");
      assertThat(result.isFirstLogin()).isFalse();
      assertThat(result.isActivationRequired()).isFalse();
      assertThat(user.getLastSeenAt()).isNotNull();
      verify(accountActivationService, never()).issueToken(any(), any());
      verify(userRepository).save(user);
    }

    @Test
    void shouldRejectUnsupportedPrincipals() {
      LoginRequest request = new LoginRequest();
      request.setEmployeeNumber("000001");
      request.setPassword("secret");
      when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
          .thenReturn(authentication);
      when(authentication.getPrincipal())
          .thenReturn(
              new org.springframework.security.core.userdetails.User("000001", "hash", List.of()));

      assertThatThrownBy(() -> service.login(request, "127.0.0.1"))
          .isInstanceOf(
              org.springframework.security.authentication.AuthenticationServiceException.class)
          .hasMessage("Tipo de usuario no soportado");
    }

    @Test
    void shouldThrowWhenAuthenticatedUserCannotBeLoaded() {
      UUID userId = UUID.randomUUID();
      LoginRequest request = new LoginRequest();
      request.setEmployeeNumber("EMP-1");
      request.setPassword("secret");
      AppUserDetails userDetails =
          new AppUserDetails(
              userId,
              "EMP-1",
              "hash",
              "USER",
              false,
              List.of(new SimpleGrantedAuthority("ROLE_USER")));
      when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
          .thenReturn(authentication);
      when(authentication.getPrincipal()).thenReturn(userDetails);
      when(userRepository.findById(userId)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.login(request, "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Usuario no encontrado");
    }
  }

  @Nested
  class ChangePassword {

    @Test
    void shouldRejectWrongCurrentPasswordForNonFirstLoginUsers() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "EMP-1", SystemRole.USER);
      user.setFirstLogin(false);
      ChangePasswordRequest request = new ChangePasswordRequest();
      request.setCurrentPassword("bad-password");
      request.setNewPassword("new-password");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(passwordEncoder.matches("bad-password", "hash")).thenReturn(false);

      assertThatThrownBy(() -> service.changePassword(userId, request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("La contraseña actual es incorrecta");

      verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRequireCurrentPasswordEvenOnFirstLogin() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "EMP-1", SystemRole.USER);
      user.setFirstLogin(true);
      ChangePasswordRequest request = new ChangePasswordRequest();
      request.setCurrentPassword(null);
      request.setNewPassword("new-password");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));

      assertThatThrownBy(() -> service.changePassword(userId, request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("La contraseña actual es incorrecta");

      verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldChangePasswordWhenCurrentPasswordIsCorrect() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "EMP-1", SystemRole.USER);
      user.setFirstLogin(false);
      ChangePasswordRequest request = new ChangePasswordRequest();
      request.setCurrentPassword("old-password");
      request.setNewPassword("new-password");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(passwordEncoder.matches("old-password", "hash")).thenReturn(true);
      when(passwordEncoder.encode("new-password")).thenReturn("encoded-new-password");

      service.changePassword(userId, request, "127.0.0.1");

      assertThat(user.getPasswordHash()).isEqualTo("encoded-new-password");
      assertThat(user.isFirstLogin()).isFalse();
      verify(userRepository).save(user);
      verify(accountActivationService).discardTokens(userId);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("PASSWORD_CHANGE")
                  .userId(userId)
                  .employeeNumber("EMP-1")
                  .ipAddress("127.0.0.1")
                  .description("Contraseña cambiada")
                  .build());
    }
  }

  @Nested
  class RequestPasswordReset {

    @Test
    void shouldCreateResetTokenAndSendEmailWhenUserExists() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "EMP-1", SystemRole.USER);
      ForgotPasswordRequest request = new ForgotPasswordRequest();
      request.setEmployeeNumber("EMP-1");
      when(userRepository.findByEmployeeNumber("EMP-1")).thenReturn(Optional.of(user));
      ReflectionTestUtils.setField(service, "resetTokenExpirationHours", 12);

      service.requestPasswordReset(request, "127.0.0.1");

      ArgumentCaptor<PasswordResetToken> tokenCaptor =
          ArgumentCaptor.forClass(PasswordResetToken.class);
      verify(passwordResetTokenRepository).deleteByUserId(userId);
      verify(passwordResetTokenRepository).save(tokenCaptor.capture());
      assertThat(tokenCaptor.getValue().getUser()).isEqualTo(user);
      assertThat(tokenCaptor.getValue().getToken()).isNotBlank();
      assertThat(tokenCaptor.getValue().getExpiresAt())
          .isAfter(
              tokenCaptor.getValue().getCreatedAt() == null
                  ? tokenCaptor.getValue().getExpiresAt().minusHours(12).minusSeconds(1)
                  : tokenCaptor.getValue().getCreatedAt());
      verify(emailApplicationService)
          .sendPasswordResetEmail(
              user.getEmail(), tokenCaptor.getValue().getToken(), user.getFullName());
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("RESET_PASSWORD_REQUEST")
                  .userId(userId)
                  .employeeNumber("EMP-1")
                  .ipAddress("127.0.0.1")
                  .description("Solicitud de reset de contraseña")
                  .build());
    }

    @Test
    void shouldDoNothingWhenUserDoesNotExist() {
      ForgotPasswordRequest request = new ForgotPasswordRequest();
      request.setEmployeeNumber("UNKNOWN");
      when(userRepository.findByEmployeeNumber("UNKNOWN")).thenReturn(Optional.empty());

      service.requestPasswordReset(request, "127.0.0.1");

      verifyNoInteractions(
          passwordResetTokenRepository, emailApplicationService, auditApplicationService);
    }
  }

  @Nested
  class ResetPassword {

    @Test
    void shouldRejectInvalidOrUsedTokens() {
      ResetPasswordRequest request = new ResetPasswordRequest();
      request.setToken("bad-token");
      request.setNewPassword("new-password");
      when(passwordResetTokenRepository.findByTokenAndUsedFalse("bad-token"))
          .thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.resetPassword(request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Token inválido o ya utilizado");
    }

    @Test
    void shouldRejectExpiredTokens() {
      ResetPasswordRequest request = new ResetPasswordRequest();
      request.setToken("expired-token");
      request.setNewPassword("new-password");
      PasswordResetToken token =
          new PasswordResetToken(
              user(UUID.randomUUID(), "EMP-1", SystemRole.USER),
              "expired-token",
              java.time.OffsetDateTime.now().minusMinutes(1));
      when(passwordResetTokenRepository.findByTokenAndUsedFalse("expired-token"))
          .thenReturn(Optional.of(token));

      assertThatThrownBy(() -> service.resetPassword(request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El token ha expirado");
    }

    @Test
    void shouldResetPasswordMarkTokenAsUsedAndAuditIt() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "EMP-1", SystemRole.USER);
      PasswordResetToken token =
          new PasswordResetToken(user, "valid-token", java.time.OffsetDateTime.now().plusHours(1));
      ResetPasswordRequest request = new ResetPasswordRequest();
      request.setToken("valid-token");
      request.setNewPassword("new-password");
      when(passwordResetTokenRepository.findByTokenAndUsedFalse("valid-token"))
          .thenReturn(Optional.of(token));
      when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");

      service.resetPassword(request, "127.0.0.1");

      assertThat(user.getPasswordHash()).isEqualTo("encoded-password");
      assertThat(user.isFirstLogin()).isFalse();
      assertThat(token.isUsed()).isTrue();
      verify(userRepository).save(user);
      verify(passwordResetTokenRepository).save(token);
      verify(accountActivationService).discardTokens(userId);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("RESET_PASSWORD_COMPLETE")
                  .userId(userId)
                  .employeeNumber("EMP-1")
                  .ipAddress("127.0.0.1")
                  .description("Reset de contraseña completado")
                  .build());
    }
  }

  @Nested
  class Logout {

    @Test
    void shouldAuditTheLogout() {
      UUID userId = UUID.randomUUID();
      User user = user(userId, "000001", SystemRole.USER);
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));

      service.logout(userId, "127.0.0.1");

      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("LOGOUT")
                  .userId(userId)
                  .employeeNumber("000001")
                  .ipAddress("127.0.0.1")
                  .description("Cierre de sesion")
                  .build());
    }
  }

  @Nested
  class GetMe {

    @Test
    void shouldMapCurrentUserToDto() {
      UUID userId = UUID.randomUUID();
      when(userRepository.findById(userId))
          .thenReturn(Optional.of(user(userId, "EMP-1", SystemRole.ADMIN)));

      var result = service.getMe(userId);

      assertThat(result.getEmployeeNumber()).isEqualTo("EMP-1");
      assertThat(result.getSystemRole()).isEqualTo("ADMIN");
    }
  }
}
