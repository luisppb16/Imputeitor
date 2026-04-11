/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.shared.infrastructure.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Getter
public class AppUserDetails implements UserDetails {

  private final UUID userId;
  private final String employeeNumber;
  private final String passwordHash;
  private final String role;
  private final boolean firstLogin;
  private final List<GrantedAuthority> authorities;

  public AppUserDetails(
      UUID userId,
      String employeeNumber,
      String passwordHash,
      String role,
      boolean firstLogin,
      List<GrantedAuthority> authorities) {
    this.userId = userId;
    this.employeeNumber = employeeNumber;
    this.passwordHash = passwordHash;
    this.role = role;
    this.firstLogin = firstLogin;
    this.authorities = authorities;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return employeeNumber;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return true;
  }
}
