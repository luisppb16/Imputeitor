/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class UserTest {

  @Nested
  class CompleteActivation {

    @Test
    void shouldSetThePasswordAndFinishTheFirstLogin() {
      User user = new User("000001", "user@example.com", "hash", "Ana", "López", SystemRole.USER);

      user.completeActivation("new-hash");

      assertThat(user.getPasswordHash()).isEqualTo("new-hash");
      assertThat(user.isFirstLogin()).isFalse();
    }
  }

  @Nested
  class GetFullName {

    @Test
    void shouldReturnFirstAndLastNameWhenBothArePresent() {
      User user = new User("EMP-1", "user@example.com", "hash", "Ana", "López", SystemRole.ADMIN);

      assertThat(user.getFullName()).isEqualTo("Ana López");
    }

    @Test
    void shouldReturnFirstNameWhenLastNameIsMissing() {
      User user = new User("EMP-1", "user@example.com", "hash", "Ana", null, SystemRole.USER);

      assertThat(user.getFullName()).isEqualTo("Ana");
    }

    @Test
    void shouldReturnEmployeeNumberWhenFirstNameIsMissing() {
      User user = new User("EMP-1", "user@example.com", "hash", null, "López", SystemRole.USER);

      assertThat(user.getFullName()).isEqualTo("EMP-1");
    }
  }
}
