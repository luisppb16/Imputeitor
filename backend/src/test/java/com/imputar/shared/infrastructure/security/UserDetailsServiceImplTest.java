/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

  @Mock private UserRepository userRepository;

  @InjectMocks private UserDetailsServiceImpl service;

  @Nested
  class LoadUserByUsername {

    @Test
    void shouldReturnAppUserDetailsWhenActiveUserExists() {
      User user = new User("EMP-1", "user@example.com", "hash", "Ana", "López", SystemRole.ADMIN);
      UUID userId = UUID.randomUUID();
      ReflectionTestUtils.setField(user, "id", userId);
      when(userRepository.findByEmployeeNumberAndActiveTrue("EMP-1")).thenReturn(Optional.of(user));

      AppUserDetails result = (AppUserDetails) service.loadUserByUsername("EMP-1");

      assertThat(result.getUserId()).isEqualTo(userId);
      assertThat(result.getUsername()).isEqualTo("EMP-1");
      assertThat(result.getPassword()).isEqualTo("hash");
      assertThat(result.getRole()).isEqualTo("ADMIN");
      assertThat(result.getAuthorities())
          .extracting(Object::toString)
          .containsExactly("ROLE_ADMIN");
    }

    @Test
    void shouldThrowWhenActiveUserDoesNotExist() {
      when(userRepository.findByEmployeeNumberAndActiveTrue("EMP-404"))
          .thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.loadUserByUsername("EMP-404"))
          .isInstanceOf(UsernameNotFoundException.class)
          .hasMessage("Usuario no encontrado: EMP-404");
    }
  }
}
