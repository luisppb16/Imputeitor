package com.imputar.projects.application.dto;
import lombok.Data;
import java.math.BigDecimal;
@Data
public class UpdateProjectRequest {
    private String name;
    private String description;
    private Boolean active;
    private BigDecimal weeklyTargetHoursOverride;
}
