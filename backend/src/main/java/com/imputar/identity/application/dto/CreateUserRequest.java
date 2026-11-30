/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CreateUserRequest {
  @NotBlank
  @Pattern(regexp = "^\\d{6}$", message = "El numero de empleado debe tener 6 digitos")
  private String employeeNumber;

  @NotBlank @Email private String email;
  private String firstName;
  private String lastName;
  private String systemRole;
}
