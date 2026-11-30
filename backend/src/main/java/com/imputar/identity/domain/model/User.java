/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.model;

import com.imputar.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User extends BaseEntity {

  @Column(name = "employee_number", unique = true, nullable = false)
  private String employeeNumber;

  @Column(unique = true, nullable = false)
  private String email;

  @Column(name = "password_hash", nullable = false)
  @Setter(AccessLevel.NONE)
  private String passwordHash;

  @Column(name = "first_name")
  private String firstName;

  @Column(name = "last_name")
  private String lastName;

  @Enumerated(EnumType.STRING)
  @Column(name = "system_role", nullable = false)
  private SystemRole systemRole = SystemRole.USER;

  @Column(name = "first_login", nullable = false)
  private boolean firstLogin = true;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "last_seen_at")
  private OffsetDateTime lastSeenAt;

  public User(
      String employeeNumber,
      String email,
      String passwordHash,
      String firstName,
      String lastName,
      SystemRole systemRole) {
    this.employeeNumber = employeeNumber;
    this.email = email;
    this.passwordHash = passwordHash;
    this.firstName = firstName;
    this.lastName = lastName;
    this.systemRole = systemRole;
    this.firstLogin = true;
    this.active = true;
  }

  public String getFullName() {
    if (firstName != null && lastName != null) return firstName + " " + lastName;
    if (firstName != null) return firstName;
    return employeeNumber;
  }

  public void changePassword(String newPasswordHash) {
    this.passwordHash = newPasswordHash;
  }

  public void completeActivation(String newPasswordHash) {
    this.passwordHash = newPasswordHash;
    this.firstLogin = false;
  }
}
