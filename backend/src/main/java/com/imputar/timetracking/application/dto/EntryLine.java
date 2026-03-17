package com.imputar.timetracking.application.dto;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
@Data
public class EntryLine {
    @NotNull private UUID projectId;
    @NotNull private LocalDate entryDate;
    @NotNull private BigDecimal hours;
    private String notes;
}
