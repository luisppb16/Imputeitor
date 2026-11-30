/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ActivateAccountRequest {
  @NotBlank(message = "El token es obligatorio")
  private String token;

  @NotBlank(message = "La contrasena es obligatoria")
  @Size(min = 8, message = "La contrasena debe tener al menos 8 caracteres")
  private String newPassword;
}
