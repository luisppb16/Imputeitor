package com.imputar.projects.application.dto;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.math.BigDecimal;
@Data
public class CreateProjectRequest {
    @NotBlank private String code;
    @NotBlank private String name;
    private String description;
    private BigDecimal weeklyTargetHoursOverride;
}
