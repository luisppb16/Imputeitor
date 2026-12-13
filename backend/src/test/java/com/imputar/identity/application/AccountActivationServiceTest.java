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

import com.imputar.identity.application.dto.ActivateAccountRequest;
import com.imputar.identity.application.dto.ResendActivationRequest;
import com.imputar.identity.domain.model.AccountActivationToken;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.AccountActivationTokenRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class AccountActivationServiceTest {

  @Mock private UserRepository userRepository;

  @Mock private AccountActivationTokenRepository accountActivationTokenRepository;

  @Mock private PasswordEncoder passwordEncoder;

  @Mock private EmailApplicationService emailApplicationService;

  @Mock private AuditApplicationService auditApplicationService;

  @InjectMocks private AccountActivationService service;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(service, "expirationHours", 72);
    ReflectionTestUtils.setField(service, "logToken", false);
  }

  private User user(UUID id) {
    User user = new User("000123", "ana@example.com", "hash", "Ana", "López", SystemRole.USER);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  private AccountActivationToken token(User user, OffsetDateTime expiresAt) {
    return new AccountActivationToken(user, "token-value", expiresAt);
  }

  @Nested
  class IssueToken {

    @Test
    void shouldPersistTokenSendEmailAndAuditIt() {
      User user = user(UUID.randomUUID());

      service.issueToken(user, "127.0.0.1");

      ArgumentCaptor<AccountActivationToken> captor =
          ArgumentCaptor.forClass(AccountActivationToken.class);
      verify(accountActivationTokenRepository).deleteByUserId(user.getId());
      verify(accountActivationTokenRepository).save(captor.capture());
      assertThat(captor.getValue().getUser()).isEqualTo(user);
      assertThat(captor.getValue().getToken()).isNotBlank();
      assertThat(captor.getValue().getExpiresAt()).isAfter(OffsetDateTime.now().plusHours(71));
      verify(emailApplicationService)
          .sendActivationEmail(user.getEmail(), user.getFullName(), captor.getValue().getToken());
      verify(auditApplicationService).log(any(AuditLogEntry.class));
    }

    @Test
    void shouldDispatchTheEmailAfterCommitWhenATransactionIsActive() {
      User user = user(UUID.randomUUID());
      TransactionSynchronizationManager.initSynchronization();
      try {
        service.issueToken(user, "127.0.0.1");
        TransactionSynchronizationManager.getSynchronizations()
            .forEach(TransactionSynchronization::afterCommit);
      } finally {
        TransactionSynchronizationManager.clearSynchronization();
      }

      verify(emailApplicationService).sendActivationEmail(any(), any(), any());
    }

    @Test
    void shouldLogTheTokenWhenConfigured() {
      ReflectionTestUtils.setField(service, "logToken", true);
      User user = user(UUID.randomUUID());

      service.issueToken(user, "127.0.0.1");

      verify(accountActivationTokenRepository).save(any(AccountActivationToken.class));
      verify(emailApplicationService).sendActivationEmail(any(), any(), any());
    }
  }

  @Nested
  class Activate {

    @Test
    void shouldSetPasswordAndCompleteActivation() {
      UUID userId = UUID.randomUUID();
      User user = user(userId);
      AccountActivationToken activationToken = token(user, OffsetDateTime.now().plusHours(1));
      ActivateAccountRequest request = new ActivateAccountRequest();
      request.setToken("token-value");
      request.setNewPassword("new-password");
      when(accountActivationTokenRepository.findByTokenAndUsedFalse("token-value"))
          .thenReturn(Optional.of(activationToken));
      when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");

      service.activate(request, "127.0.0.1");

      assertThat(user.getPasswordHash()).isEqualTo("encoded-password");
      assertThat(user.isFirstLogin()).isFalse();
      assertThat(activationToken.isUsed()).isTrue();
      verify(userRepository).save(user);
      verify(accountActivationTokenRepository).save(activationToken);
      verify(auditApplicationService).log(any(AuditLogEntry.class));
    }

    @Test
    void shouldRejectUnknownOrUsedTokens() {
      ActivateAccountRequest request = new ActivateAccountRequest();
      request.setToken("bad-token");
      request.setNewPassword("new-password");
      when(accountActivationTokenRepository.findByTokenAndUsedFalse("bad-token"))
          .thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.activate(request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Token de activacion invalido o ya utilizado");
    }

    @Test
    void shouldRejectExpiredTokens() {
      User user = user(UUID.randomUUID());
      AccountActivationToken activationToken = token(user, OffsetDateTime.now().minusMinutes(1));
      ActivateAccountRequest request = new ActivateAccountRequest();
      request.setToken("token-value");
      request.setNewPassword("new-password");
      when(accountActivationTokenRepository.findByTokenAndUsedFalse("token-value"))
          .thenReturn(Optional.of(activationToken));

      assertThatThrownBy(() -> service.activate(request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El token de activacion ha expirado");
    }

    @Test
    void shouldRejectAlreadyActivatedAccounts() {
      User user = user(UUID.randomUUID());
      user.completeActivation("encoded");
      AccountActivationToken activationToken = token(user, OffsetDateTime.now().plusHours(1));
      ActivateAccountRequest request = new ActivateAccountRequest();
      request.setToken("token-value");
      request.setNewPassword("new-password");
      when(accountActivationTokenRepository.findByTokenAndUsedFalse("token-value"))
          .thenReturn(Optional.of(activationToken));

      assertThatThrownBy(() -> service.activate(request, "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("La cuenta ya esta activada");
    }

    @Test
    void shouldRejectInactiveUsers() {
      User user = user(UUID.randomUUID());
      user.setActive(false);
      AccountActivationToken activationToken = token(user, OffsetDateTime.now().plusHours(1));
      ActivateAccountRequest request = new ActivateAccountRequest();
      request.setToken("token-value");
      request.setNewPassword("new-password");
      when(accountActivationTokenRepository.findByTokenAndUsedFalse("token-value"))
          .thenReturn(Optional.of(activationToken));

      assertThatThrownBy(() -> service.activate(request, "127.0.0.1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("La cuenta esta desactivada");
    }
  }

  @Nested
  class Resend {

    @Test
    void shouldIssueANewTokenForPendingAccounts() {
      UUID userId = UUID.randomUUID();
      User user = user(userId);
      ResendActivationRequest request = new ResendActivationRequest();
      request.setEmployeeNumber("000123");
      when(userRepository.findByEmployeeNumberAndActiveTrue("000123"))
          .thenReturn(Optional.of(user));

      service.resend(request, "127.0.0.1");

      verify(accountActivationTokenRepository).deleteByUserId(userId);
      verify(accountActivationTokenRepository).save(any(AccountActivationToken.class));
      verify(emailApplicationService).sendActivationEmail(any(), any(), any());
    }

    @Test
    void shouldDoNothingForUnknownAccounts() {
      ResendActivationRequest request = new ResendActivationRequest();
      request.setEmployeeNumber("000999");
      when(userRepository.findByEmployeeNumberAndActiveTrue("000999")).thenReturn(Optional.empty());

      service.resend(request, "127.0.0.1");

      verifyNoInteractions(
          accountActivationTokenRepository, emailApplicationService, auditApplicationService);
    }

    @Test
    void shouldDoNothingForActivatedAccounts() {
      User user = user(UUID.randomUUID());
      user.completeActivation("encoded");
      ResendActivationRequest request = new ResendActivationRequest();
      request.setEmployeeNumber("000123");
      when(userRepository.findByEmployeeNumberAndActiveTrue("000123"))
          .thenReturn(Optional.of(user));

      service.resend(request, "127.0.0.1");

      verify(accountActivationTokenRepository, never()).save(any());
      verifyNoInteractions(emailApplicationService, auditApplicationService);
    }
  }

  @Nested
  class DiscardTokens {

    @Test
    void shouldDeleteTokensByUserId() {
      UUID userId = UUID.randomUUID();

      service.discardTokens(userId);

      verify(accountActivationTokenRepository).deleteByUserId(userId);
    }
  }
}
