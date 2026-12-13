/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class EmailApplicationServiceTest {

  @Mock private JavaMailSender mailSender;

  @InjectMocks private EmailApplicationService service;

  @Nested
  class SendPasswordResetEmail {

    @Test
    void shouldSendResetEmailWhenAddressIsAllowed() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendPasswordResetEmail("user@example.com", "token-123", "Ana");

      ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
      verify(mailSender).send(captor.capture());
      assertThat(captor.getValue().getTo()).containsExactly("user@example.com");
      assertThat(captor.getValue().getSubject()).contains("Restablecimiento");
      assertThat(captor.getValue().getText()).contains("token-123");
    }

    @Test
    void shouldSkipSendingWhenCorporatePolicyRejectsAddress() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendPasswordResetEmail("user@external.com", "token-123", "Ana");

      verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendResetEmailWhenRestrictIsFalse() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendPasswordResetEmail("user@external.com", "token-123", "Ana");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendResetEmailWhenCorporateDomainIsNull() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", null);

      service.sendPasswordResetEmail("user@external.com", "token-123", "Ana");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendResetEmailWhenCorporateDomainIsBlank() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "   ");

      service.sendPasswordResetEmail("user@external.com", "token-123", "Ana");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSwallowMailSenderErrors() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      doThrow(new RuntimeException("smtp down"))
          .when(mailSender)
          .send(any(SimpleMailMessage.class));

      service.sendPasswordResetEmail("user@example.com", "token-123", "Ana");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }
  }

  @Nested
  class SendActivationEmail {

    @Test
    void shouldSendActivationEmailWithTheConfiguredExpiration() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      ReflectionTestUtils.setField(service, "activationTokenExpirationHours", 72);

      service.sendActivationEmail("user@example.com", "Ana", "token-123");

      ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
      verify(mailSender).send(captor.capture());
      assertThat(captor.getValue().getTo()).containsExactly("user@example.com");
      assertThat(captor.getValue().getSubject()).contains("Activación");
      assertThat(captor.getValue().getText()).contains("token-123", "72 horas");
    }

    @Test
    void shouldSwallowMailSenderErrors() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      doThrow(new RuntimeException("smtp down"))
          .when(mailSender)
          .send(any(SimpleMailMessage.class));

      service.sendActivationEmail("user@example.com", "Ana", "token-123");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSkipActivationEmailWhenCorporatePolicyRejectsAddress() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendActivationEmail("user@external.com", "Ana", "token-123");

      verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
  }

  @Nested
  class SendWelcomeEmail {

    @Test
    void shouldSwallowMailSenderErrors() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      ReflectionTestUtils.setField(service, "corporateDomain", "");
      doThrow(new RuntimeException("smtp down"))
          .when(mailSender)
          .send(any(SimpleMailMessage.class));

      service.sendWelcomeEmail("user@example.com", "Ana", "000001");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSkipSendingWhenCorporatePolicyRejectsAddress() {
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendWelcomeEmail("user@external.com", "Ana", "000001");

      verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendWelcomeEmailWhenRestrictIsFalse() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", false);
      ReflectionTestUtils.setField(service, "corporateDomain", "example.com");

      service.sendWelcomeEmail("user@external.com", "Ana", "000001");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendWelcomeEmailWhenCorporateDomainIsNull() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", null);

      service.sendWelcomeEmail("user@external.com", "Ana", "000001");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldSendWelcomeEmailWhenCorporateDomainIsBlank() {
      ReflectionTestUtils.setField(service, "fromEmail", "noreply@example.com");
      ReflectionTestUtils.setField(service, "frontendUrl", "https://frontend.example.com");
      ReflectionTestUtils.setField(service, "restrictToCorporateDomain", true);
      ReflectionTestUtils.setField(service, "corporateDomain", "   ");

      service.sendWelcomeEmail("user@external.com", "Ana", "000001");

      verify(mailSender).send(any(SimpleMailMessage.class));
    }
  }
}
