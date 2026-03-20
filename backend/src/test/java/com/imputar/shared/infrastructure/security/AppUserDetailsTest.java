/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class AppUserDetailsTest {

  @Test
  void shouldExposeUserDetailsContractData() {
    UUID userId = UUID.randomUUID();
    AppUserDetails details =
        new AppUserDetails(
            userId,
            "EMP-1",
            "secret-hash",
            "ADMIN",
            true,
            List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

    assertThat(details.getUserId()).isEqualTo(userId);
    assertThat(details.getUsername()).isEqualTo("EMP-1");
    assertThat(details.getPassword()).isEqualTo("secret-hash");
    assertThat(details.getRole()).isEqualTo("ADMIN");
    assertThat(details.isFirstLogin()).isTrue();
    assertThat(details.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
    assertThat(details.isAccountNonExpired()).isTrue();
    assertThat(details.isAccountNonLocked()).isTrue();
    assertThat(details.isCredentialsNonExpired()).isTrue();
    assertThat(details.isEnabled()).isTrue();
  }
}
