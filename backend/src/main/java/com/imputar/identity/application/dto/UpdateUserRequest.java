/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

import jakarta.validation.constraints.Email;
import lombok.Data;

@Data
public class UpdateUserRequest {
  @Email private String email;
  private String firstName;
  private String lastName;
  private String systemRole;
  private Boolean active;
}
