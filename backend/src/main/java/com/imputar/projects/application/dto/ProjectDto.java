package com.imputar.projects.application.dto;
import lombok.*;
import java.math.BigDecimal;
import java.util.UUID;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ProjectDto {
    private UUID id;
    private String code;
    private String name;
    private String description;
    private boolean active;
    private BigDecimal weeklyTargetHoursOverride;
}
