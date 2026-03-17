package com.imputar.identity.application.dto;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
@Data
public class LoginRequest {
    @NotBlank(message = "El numero de empleado es obligatorio")
    private String employeeNumber;
    @NotBlank(message = "La contrasena es obligatoria")
    private String password;
}
