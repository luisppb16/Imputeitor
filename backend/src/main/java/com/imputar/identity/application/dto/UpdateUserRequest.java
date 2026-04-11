/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUserRequest {
  @Email
  @Size(max = 255)
  private String email;

  @Size(max = 100)
  private String firstName;

  @Size(max = 100)
  private String lastName;

  private String systemRole;
  private Boolean active;
}
