/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PasswordResetTokenTest {

  @Nested
  class IsExpired {

    @Test
    void shouldReturnTrueWhenExpirationDateIsInThePast() {
      PasswordResetToken token =
          new PasswordResetToken(new User(), "token", OffsetDateTime.now().minusMinutes(1));

      assertThat(token.isExpired()).isTrue();
    }

    @Test
    void shouldReturnFalseWhenExpirationDateIsInTheFuture() {
      PasswordResetToken token =
          new PasswordResetToken(new User(), "token", OffsetDateTime.now().plusMinutes(1));

      assertThat(token.isExpired()).isFalse();
    }
  }
}
