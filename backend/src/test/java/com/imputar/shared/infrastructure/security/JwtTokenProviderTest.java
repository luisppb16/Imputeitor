/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenProviderTest {

  private JwtTokenProvider provider;

  @BeforeEach
  void setUp() {
    provider = new JwtTokenProvider();
    ReflectionTestUtils.setField(
        provider, "jwtSecret", "0123456789012345678901234567890123456789012345678901234567890123");
    ReflectionTestUtils.setField(provider, "jwtExpiration", 60_000L);
  }

  @Nested
  class ValidateSecret {

    @Test
    void shouldAcceptAConfiguredSecret() {
      assertThatCode(provider::validateSecret).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectShortSecrets() {
      ReflectionTestUtils.setField(provider, "jwtSecret", "short");

      assertThatThrownBy(provider::validateSecret)
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("app.jwt.secret debe tener al menos 32 caracteres");
    }

    @Test
    void shouldRejectNullSecrets() {
      ReflectionTestUtils.setField(provider, "jwtSecret", null);

      assertThatThrownBy(provider::validateSecret)
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("app.jwt.secret debe tener al menos 32 caracteres");
    }

    @Test
    void shouldAcceptSecretsWithExactly32Bytes() {
      ReflectionTestUtils.setField(provider, "jwtSecret", "01234567890123456789012345678901");

      assertThatCode(provider::validateSecret).doesNotThrowAnyException();
    }
  }

  @Nested
  class GenerateAndParseToken {

    @Test
    void shouldGenerateTokenAndExposeAllClaims() {
      UUID userId = UUID.randomUUID();

      String token = provider.generateToken(userId, "EMP-1", "ADMIN");

      assertThat(provider.validateToken(token)).isTrue();
      assertThat(provider.getEmployeeNumber(token)).isEqualTo("EMP-1");
      assertThat(provider.getUserId(token)).isEqualTo(userId.toString());
      assertThat(provider.getRole(token)).isEqualTo("ADMIN");
    }
  }

  @Nested
  class ValidateToken {

    @Test
    void shouldReturnFalseForMalformedTokens() {
      assertThat(provider.validateToken("not-a-jwt")).isFalse();
      assertThat(provider.validateToken(null)).isFalse();
    }

    @Test
    void shouldReturnFalseForExpiredToken() {
      ReflectionTestUtils.setField(provider, "jwtExpiration", -100L);

      String token = provider.generateToken(UUID.randomUUID(), "EMP-123", "USER");

      assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void shouldReturnFalseForBlankTokens() {
      assertThat(provider.validateToken("")).isFalse();
      assertThat(provider.validateToken("   ")).isFalse();
    }

    @Test
    void shouldReturnFalseForTokensSignedWithAnotherKey() {
      JwtTokenProvider otherProvider = new JwtTokenProvider();
      ReflectionTestUtils.setField(
          otherProvider, "jwtSecret", "another-secret-another-secret-another-secret-1234");
      ReflectionTestUtils.setField(otherProvider, "jwtExpiration", 60_000L);

      String token = otherProvider.generateToken(UUID.randomUUID(), "EMP-2", "USER");

      assertThat(provider.validateToken(token)).isFalse();
    }
  }
}
