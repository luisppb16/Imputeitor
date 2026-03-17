package com.imputar.identity.application.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.UUID;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class UserDto {
    private UUID id;
    private String employeeNumber;
    private String email;
    private String firstName;
    private String lastName;
    private String fullName;
    private String systemRole;
    private boolean firstLogin;
    private boolean active;
}
