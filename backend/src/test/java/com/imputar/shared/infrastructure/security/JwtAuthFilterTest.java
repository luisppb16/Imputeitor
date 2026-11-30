/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.identity.application.UserPresenceService;
import jakarta.servlet.FilterChain;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

  @Mock private JwtTokenProvider jwtTokenProvider;

  @Mock private UserDetailsServiceImpl userDetailsService;

  @Mock private UserPresenceService userPresenceService;

  @Mock private FilterChain filterChain;

  @InjectMocks private JwtAuthFilter filter;

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private UUID anyUuid() {
    return org.mockito.ArgumentMatchers.any(UUID.class);
  }

  @Nested
  class DoFilterInternal {

    @Test
    void shouldSkipAuthenticationWhenAuthorizationHeaderIsMissing() throws Exception {
      MockHttpServletRequest request = new MockHttpServletRequest();
      MockHttpServletResponse response = new MockHttpServletResponse();

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
      verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldAuthenticateAndMarkUserAsSeenWhenTokenIsValid() throws Exception {
      UUID userId = UUID.randomUUID();
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.addHeader("Authorization", "Bearer valid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      AppUserDetails userDetails =
          new AppUserDetails(userId, "EMP-1", "hash", "ADMIN", false, List.of());
      when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
      when(jwtTokenProvider.getEmployeeNumber("valid-token")).thenReturn("EMP-1");
      when(userDetailsService.loadUserByUsername("EMP-1")).thenReturn(userDetails);

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
      assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal())
          .isEqualTo(userDetails);
      verify(userPresenceService).markSeen(userId);
      verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldBlockRequestsWhenActivationIsPending() throws Exception {
      UUID userId = UUID.randomUUID();
      MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
      request.addHeader("Authorization", "Bearer valid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      AppUserDetails userDetails =
          new AppUserDetails(userId, "000123", "hash", "USER", true, List.of());
      when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
      when(jwtTokenProvider.getEmployeeNumber("valid-token")).thenReturn("000123");
      when(userDetailsService.loadUserByUsername("000123")).thenReturn(userDetails);

      filter.doFilterInternal(request, response, filterChain);

      assertThat(response.getStatus()).isEqualTo(403);
      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
      verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void shouldAllowAccountEndpointsWhileActivationIsPending() throws Exception {
      UUID userId = UUID.randomUUID();
      MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
      request.addHeader("Authorization", "Bearer valid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      AppUserDetails userDetails =
          new AppUserDetails(userId, "000123", "hash", "USER", true, List.of());
      when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
      when(jwtTokenProvider.getEmployeeNumber("valid-token")).thenReturn("000123");
      when(userDetailsService.loadUserByUsername("000123")).thenReturn(userDetails);

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
      verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldContinueWithoutAuthenticationWhenTheTokenIsInvalid() throws Exception {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.addHeader("Authorization", "Bearer invalid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      when(jwtTokenProvider.validateToken("invalid-token")).thenReturn(false);

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
      verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldAuthenticatePlainUserDetailsWithoutMarkingPresence() throws Exception {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.addHeader("Authorization", "Bearer valid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      org.springframework.security.core.userdetails.User plainUser =
          new org.springframework.security.core.userdetails.User("EMP-1", "hash", List.of());
      when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
      when(jwtTokenProvider.getEmployeeNumber("valid-token")).thenReturn("EMP-1");
      when(userDetailsService.loadUserByUsername("EMP-1")).thenReturn(plainUser);

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
      verify(userPresenceService, never()).markSeen(anyUuid());
      verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldSwallowAuthenticationExceptionsAndContinueFilterChain() throws Exception {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.addHeader("Authorization", "Bearer valid-token");
      MockHttpServletResponse response = new MockHttpServletResponse();
      when(jwtTokenProvider.validateToken("valid-token")).thenReturn(true);
      when(jwtTokenProvider.getEmployeeNumber("valid-token")).thenReturn("EMP-1");
      doThrow(new RuntimeException("boom")).when(userDetailsService).loadUserByUsername("EMP-1");

      filter.doFilterInternal(request, response, filterChain);

      assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
      verify(userPresenceService, never()).markSeen(anyUuid());
      verify(filterChain).doFilter(request, response);
    }
  }
}
