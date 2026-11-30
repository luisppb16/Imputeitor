/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChangePasswordRequest {
  @NotBlank(message = "La contrasena actual es obligatoria")
  private String currentPassword;

  @NotBlank
  @Size(min = 8, message = "La contrasena debe tener al menos 8 caracteres")
  private String newPassword;
}
