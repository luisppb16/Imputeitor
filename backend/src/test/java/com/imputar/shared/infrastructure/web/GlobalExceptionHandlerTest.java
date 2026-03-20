/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityNotFoundException;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  static class ValidationTarget {
    void submit(String email) {}
  }

  @Nested
  class HandleValidation {

    @Test
    void shouldReturnBadRequestForValidationErrors() throws Exception {
      BeanPropertyBindingResult bindingResult =
          new BeanPropertyBindingResult(new ValidationTarget(), "target");
      bindingResult.addError(new FieldError("target", "email", "must be valid"));
      Method method = ValidationTarget.class.getDeclaredMethod("submit", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      var response =
          handler.handleValidation(new MethodArgumentNotValidException(parameter, bindingResult));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(response.getBody()).isNotNull();
      assertThat(response.getBody().isSuccess()).isFalse();
      assertThat(response.getBody().getMessage()).isEqualTo("Errores de validación");
    }
  }

  @Nested
  class SpecificHandlers {

    @Test
    void shouldReturnNotFoundForEntityNotFoundException() {
      var response = handler.handleNotFound(new EntityNotFoundException("missing"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
      assertThat(response.getBody().getMessage()).isEqualTo("missing");
    }

    @Test
    void shouldReturnUnauthorizedForBadCredentials() {
      var response = handler.handleBadCredentials(new BadCredentialsException("bad"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
      assertThat(response.getBody().getMessage()).isEqualTo("Credenciales incorrectas");
    }

    @Test
    void shouldReturnForbiddenForAccessDenied() {
      var response = handler.handleAccessDenied(new AccessDeniedException("forbidden"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
      assertThat(response.getBody().getMessage()).isEqualTo("Acceso denegado");
    }

    @Test
    void shouldReturnBadRequestForIllegalArgument() {
      var response = handler.handleIllegalArgument(new IllegalArgumentException("bad input"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(response.getBody().getMessage()).isEqualTo("bad input");
    }

    @Test
    void shouldReturnBadRequestForIllegalState() {
      var response = handler.handleIllegalState(new IllegalStateException("bad state"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(response.getBody().getMessage()).isEqualTo("bad state");
    }

    @Test
    void shouldReturnInternalServerErrorForUnexpectedExceptions() {
      var response = handler.handleGeneral(new RuntimeException("boom"));

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(response.getBody().getMessage()).isEqualTo("Error interno del servidor");
    }
  }
}
