package com.imputar.timetracking.application.dto;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class TimeEntryDto {
    private UUID id;
    private UUID userId;
    private UUID projectId;
    private LocalDate entryDate;
    private BigDecimal hours;
    private String notes;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private UUID lastModifiedBy;
}
