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

    @Async
    public void sendPasswordResetEmail(String toEmail, String token, String employeeName) {
        if (!isEmailAllowed(toEmail)) {
            log.warn("Email {} no está permitido por la política de dominio corporativo", toEmail);
            return;
        }
        try {
            String resetUrl = frontendUrl + "/reset-password?token=" + token;
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Restablecimiento de contraseña - Sistema de Imputación");
            message.setText(buildResetEmailBody(employeeName, resetUrl));
            mailSender.send(message);
            log.info("Email de reset enviado a {}", toEmail);
        } catch (Exception e) {
            log.error("Error al enviar email a {}: {}", toEmail, e.getMessage());
        }
    }

    @Async
    public void sendWelcomeEmail(String toEmail, String employeeName, String employeeNumber) {
        if (!isEmailAllowed(toEmail)) return;
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Bienvenido al Sistema de Imputación de Horas");
            message.setText(buildWelcomeEmailBody(employeeName, employeeNumber));
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Error al enviar email de bienvenida a {}: {}", toEmail, e.getMessage());
        }
    }

    private boolean isEmailAllowed(String email) {
        if (!restrictToCorporateDomain || corporateDomain == null || corporateDomain.isBlank()) return true;
        return email.endsWith("@" + corporateDomain);
    }

    private String buildResetEmailBody(String name, String resetUrl) {
        return String.format("""
                Hola %s,
                
                Has solicitado restablecer tu contraseña en el Sistema de Imputación de Horas.
                
                Haz clic en el siguiente enlace para continuar:
                %s
                
                Este enlace expirará en 24 horas.
                
                Si no solicitaste este cambio, ignora este mensaje.
                
                Sistema de Imputación de Horas
                """, name, resetUrl);
    }

    private String buildWelcomeEmailBody(String name, String employeeNumber) {
        return String.format("""
                Hola %s,
                
                Tu cuenta en el Sistema de Imputación de Horas ha sido creada.
                
                - Número de empleado: %s
                - Contraseña inicial: %s (deberás cambiarla en tu primer acceso)
                
                Accede al sistema en: %s
                
                Sistema de Imputación de Horas
                """, name, employeeNumber, employeeNumber, frontendUrl);
    }
}

