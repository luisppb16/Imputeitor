package com.imputar.timetracking.domain.model;
import com.imputar.shared.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
@Entity
@Table(name = "time_entries")
@Getter @Setter @NoArgsConstructor
public class TimeEntry extends BaseEntity {
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "project_id", nullable = false)
    private UUID projectId;
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal hours;
    @Column(columnDefinition = "TEXT")
    private String notes;
    @Column(name = "last_modified_by")
    private UUID lastModifiedBy;
    public TimeEntry(UUID userId, UUID projectId, LocalDate entryDate, BigDecimal hours, String notes) {
        this.userId = userId; this.projectId = projectId;
        this.entryDate = entryDate; this.hours = hours; this.notes = notes;
    }
}
