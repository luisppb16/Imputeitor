package com.imputar.timetracking.application.dto;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ValidationWarning {
    private String type;
    private LocalDate date;
    private BigDecimal totalHours;
    private BigDecimal limitHours;
    private String message;
}
