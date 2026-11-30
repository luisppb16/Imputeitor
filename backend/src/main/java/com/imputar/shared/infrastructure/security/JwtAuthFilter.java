/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import com.imputar.identity.application.UserPresenceService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthFilter extends OncePerRequestFilter {

  private static final List<String> PENDING_ACTIVATION_PATHS =
      List.of(
          "/api/auth/activate", "/api/auth/activation/resend", "/api/auth/me", "/api/auth/logout");

  private final JwtTokenProvider jwtTokenProvider;
  private final UserDetailsServiceImpl userDetailsService;
  private final UserPresenceService userPresenceService;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    try {
      String jwt = extractToken(request);
      if (StringUtils.hasText(jwt) && jwtTokenProvider.validateToken(jwt)) {
        String employeeNumber = jwtTokenProvider.getEmployeeNumber(jwt);
        UserDetails userDetails = userDetailsService.loadUserByUsername(employeeNumber);
        if (userDetails instanceof AppUserDetails appUser
            && appUser.isFirstLogin()
            && !PENDING_ACTIVATION_PATHS.contains(request.getRequestURI())) {
          response.setStatus(HttpServletResponse.SC_FORBIDDEN);
          response.setContentType("application/json;charset=UTF-8");
          response
              .getWriter()
              .write("{\"success\":false,\"message\":\"Debes activar tu cuenta para continuar\"}");
          return;
        }
        UsernamePasswordAuthenticationToken auth =
            new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
        if (userDetails instanceof AppUserDetails appUser) {
          userPresenceService.markSeen(appUser.getUserId());
        }
      } else {
        SecurityContextHolder.clearContext();
      }
    } catch (RuntimeException e) {
      log.error("Error al procesar autenticación JWT", e);
      SecurityContextHolder.clearContext();
    }
    filterChain.doFilter(request, response);
  }

  private String extractToken(HttpServletRequest request) {
    String header = request.getHeader("Authorization");
    if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
      return header.substring(7);
    }
    return null;
  }
}
