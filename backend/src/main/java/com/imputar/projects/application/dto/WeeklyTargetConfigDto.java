package com.imputar.projects.application.dto;
import lombok.*;
import java.math.BigDecimal;
import java.util.UUID;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class WeeklyTargetConfigDto {
    private UUID id;
    private BigDecimal targetHours;
    private BigDecimal dailyMaxHours;
    private Boolean warnOnExceed;
}
