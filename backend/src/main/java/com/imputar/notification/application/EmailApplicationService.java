/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.notification.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailApplicationService {

  private final JavaMailSender mailSender;

  @Value("${app.smtp.from-email}")
  private String fromEmail;

  @Value("${app.frontend.url}")
  private String frontendUrl;

  @Value("${app.smtp.restrict-to-corporate-domain:false}")
  private boolean restrictToCorporateDomain;

  @Value("${app.smtp.corporate-domain:}")
  private String corporateDomain;

  @Value("${app.password-reset.expiration-hours:24}")
  private int resetTokenExpirationHours = 24;

  @Value("${app.activation.expiration-hours:72}")
  private int activationTokenExpirationHours = 72;

  @Async
  public void sendPasswordResetEmail(String toEmail, String token, String employeeName) {
    if (!isAllowedRecipient(toEmail)) {
      return;
    }
    try {
      String resetUrl = frontendUrl + "/?view=reset&token=" + token;
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(fromEmail);
      message.setTo(toEmail);
      message.setSubject("Restablecimiento de contraseña - Sistema de Imputación");
      message.setText(buildResetEmailBody(employeeName, resetUrl));
      mailSender.send(message);
      log.info("Email de reset enviado a {}", toEmail);
    } catch (RuntimeException e) {
      log.error("Error al enviar email a {}", toEmail, e);
    }
  }

  @Async
  public void sendWelcomeEmail(String toEmail, String employeeName, String employeeNumber) {
    if (!isAllowedRecipient(toEmail)) {
      return;
    }
    try {
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(fromEmail);
      message.setTo(toEmail);
      message.setSubject("Bienvenido al Sistema de Imputación de Horas");
      message.setText(buildWelcomeEmailBody(employeeName, employeeNumber));
      mailSender.send(message);
    } catch (RuntimeException e) {
      log.error("Error al enviar email de bienvenida a {}", toEmail, e);
    }
  }

  @Async
  public void sendActivationEmail(String toEmail, String employeeName, String token) {
    if (!isAllowedRecipient(toEmail)) {
      return;
    }
    try {
      String activationUrl = frontendUrl + "/?view=activate&token=" + token;
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(fromEmail);
      message.setTo(toEmail);
      message.setSubject("Activación de tu cuenta - Sistema de Imputación de Horas");
      message.setText(buildActivationEmailBody(employeeName, activationUrl));
      mailSender.send(message);
    } catch (RuntimeException e) {
      log.error("Error al enviar email de activación a {}", toEmail, e);
    }
  }

  private boolean isAllowedRecipient(String toEmail) {
    if (restrictToCorporateDomain
        && corporateDomain != null
        && !corporateDomain.isBlank()
        && !toEmail.endsWith("@" + corporateDomain)) {
      log.warn("Email {} no está permitido por la política de dominio corporativo", toEmail);
      return false;
    }
    return true;
  }

  private String buildResetEmailBody(String name, String resetUrl) {
    return String.format(
        """
        Hola %s,

        Has solicitado restablecer tu contraseña en el Sistema de Imputación de Horas.

        Haz clic en el siguiente enlace para continuar:
        %s

        Este enlace expirará en %d horas.

        Si no solicitaste este cambio, ignora este mensaje.

        Sistema de Imputación de Horas
        """,
        name, resetUrl, resetTokenExpirationHours);
  }

  private String buildWelcomeEmailBody(String name, String employeeNumber) {
    return String.format(
        """
        Hola %s,

        Tu cuenta en el Sistema de Imputación de Horas ha sido creada.

        - Número de empleado: %s

        Accede al sistema en: %s
        En tu primer inicio de sesión recibirás un email para definir tu contraseña.

        Sistema de Imputación de Horas
        """,
        name, employeeNumber, frontendUrl);
  }

  private String buildActivationEmailBody(String name, String activationUrl) {
    return String.format(
        """
        Hola %s,

        Accede al siguiente enlace para definir la contraseña de tu cuenta:

        %s

        Este enlace expirará en %d horas.

        Si no has solicitado esta activación, ignora este mensaje.

        Sistema de Imputación de Horas
        """,
        name, activationUrl, activationTokenExpirationHours);
  }
}
