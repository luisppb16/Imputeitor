/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ApiResponseTest {

  @Nested
  class Ok {

    @Test
    void shouldBuildSuccessfulResponseWithDataOnly() {
      ApiResponse<String> response = ApiResponse.ok("value");

      assertThat(response.isSuccess()).isTrue();
      assertThat(response.getData()).isEqualTo("value");
      assertThat(response.getMessage()).isNull();
    }

    @Test
    void shouldBuildSuccessfulResponseWithMessageAndData() {
      ApiResponse<Integer> response = ApiResponse.ok("done", 7);

      assertThat(response.isSuccess()).isTrue();
      assertThat(response.getMessage()).isEqualTo("done");
      assertThat(response.getData()).isEqualTo(7);
    }
  }

  @Nested
  class Error {

    @Test
    void shouldBuildErrorResponse() {
      ApiResponse<Void> response = ApiResponse.error("boom");

      assertThat(response.isSuccess()).isFalse();
      assertThat(response.getMessage()).isEqualTo("boom");
      assertThat(response.getData()).isNull();
    }
  }
}
