/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import com.imputar.identity.application.dto.ActivateAccountRequest;
import com.imputar.identity.application.dto.ResendActivationRequest;
import com.imputar.identity.domain.model.AccountActivationToken;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.AccountActivationTokenRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.imputar.reporting.domain.model.AuditEventType;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountActivationService {

  private final UserRepository userRepository;
  private final AccountActivationTokenRepository accountActivationTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final EmailApplicationService emailApplicationService;
  private final AuditApplicationService auditApplicationService;

  @Value("${app.activation.expiration-hours:72}")
  private int expirationHours;

  @Value("${app.activation.log-token:false}")
  private boolean logToken;

  @Transactional
  public void issueToken(User user, String ipAddress) {
    accountActivationTokenRepository.deleteByUserId(user.getId());

    String token = UUID.randomUUID().toString();
    OffsetDateTime expiresAt = OffsetDateTime.now().plusHours(expirationHours);
    accountActivationTokenRepository.save(new AccountActivationToken(user, token, expiresAt));

    dispatchActivationEmail(user, token);

    if (logToken) {
      log.info("Token de activacion para {}: {}", user.getEmployeeNumber(), token);
    }

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.ACTIVATION_EMAIL_SENT.name())
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Email de activacion enviado")
            .build());
  }

  @Transactional
  public void activate(ActivateAccountRequest request, String ipAddress) {
    AccountActivationToken activationToken =
        accountActivationTokenRepository
            .findByTokenAndUsedFalse(request.getToken())
            .orElseThrow(
                () -> new IllegalArgumentException("Token de activacion invalido o ya utilizado"));

    if (activationToken.isExpired()) {
      throw new IllegalArgumentException("El token de activacion ha expirado");
    }

    User user = activationToken.getUser();
    if (!user.isActive()) {
      throw new IllegalStateException("La cuenta esta desactivada");
    }
    if (!user.isFirstLogin()) {
      throw new IllegalArgumentException("La cuenta ya esta activada");
    }

    user.completeActivation(passwordEncoder.encode(request.getNewPassword()));
    userRepository.save(user);

    activationToken.markUsed();
    accountActivationTokenRepository.save(activationToken);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType(AuditEventType.ACCOUNT_ACTIVATED.name())
            .userId(user.getId())
            .employeeNumber(user.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Cuenta activada")
            .build());
  }

  @Transactional
  public void discardTokens(UUID userId) {
    accountActivationTokenRepository.deleteByUserId(userId);
  }

  @Transactional
  public void resend(ResendActivationRequest request, String ipAddress) {
    userRepository
        .findByEmployeeNumberAndActiveTrue(request.getEmployeeNumber())
        .filter(User::isFirstLogin)
        .ifPresent(user -> issueToken(user, ipAddress));
  }

  private void dispatchActivationEmail(User user, String token) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      emailApplicationService.sendActivationEmail(user.getEmail(), user.getFullName(), token);
      return;
    }

    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            emailApplicationService.sendActivationEmail(user.getEmail(), user.getFullName(), token);
          }
        });
  }
}
