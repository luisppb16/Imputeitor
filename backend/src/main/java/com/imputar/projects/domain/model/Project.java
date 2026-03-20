/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.domain.model;
import com.imputar.shared.domain.BaseEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "projects")
@Getter @Setter @NoArgsConstructor
public class Project extends BaseEntity {
    @Column(unique = true, nullable = false)
    private String code;
    @Column(nullable = false)
    private String name;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(nullable = false)
    private boolean active = true;
    @Column(name = "weekly_target_hours_override", precision = 5, scale = 2)
    private BigDecimal weeklyTargetHoursOverride;
    public Project(String code, String name, String description) {
        this.code = code; this.name = name; this.description = description;
        this.active = true;
    }
}
