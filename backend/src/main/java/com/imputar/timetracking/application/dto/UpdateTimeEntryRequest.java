package com.imputar.timetracking.application.dto;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
@Data
public class UpdateTimeEntryRequest {
    private UUID projectId;
    private LocalDate entryDate;
    private BigDecimal hours;
    private String notes;
    private String adminReason;
}
