/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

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
    }

    @Test
    void shouldReturnFalseForExpiredToken() {
      ReflectionTestUtils.setField(provider, "jwtExpiration", -100L); // Token expired immediately

      String token = provider.generateToken(UUID.randomUUID(), "EMP-123", "USER");

      assertThat(provider.validateToken(token)).isFalse();
    }
  }
}
