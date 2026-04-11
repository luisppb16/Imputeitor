/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imputar.identity.application.dto.LoginRequest;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class AuthIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @Test
  void shouldLoginSuccessfullyAndReturnJwt() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber("ADMIN001");
    request.setPassword("ADMIN001");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.token").exists())
        .andExpect(jsonPath("$.data.user.employeeNumber").value("ADMIN001"))
        .andExpect(jsonPath("$.data.user.role").value("ADMIN"));
  }

  @Test
  void shouldFailLoginWithBadCredentials() throws Exception {
    LoginRequest request = new LoginRequest();
    request.setEmployeeNumber("ADMIN001");
    request.setPassword("WRONG_PASSWORD");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(
            status()
                .isUnauthorized()); // Or whatever status your bad credentials handler throws,
                                    // usually 401
  }
}
