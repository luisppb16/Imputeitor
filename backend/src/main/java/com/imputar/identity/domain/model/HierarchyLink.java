package com.imputar.identity.domain.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "hierarchy_links")
@Getter
@Setter
@NoArgsConstructor
public class HierarchyLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "superior_id", nullable = false)
    private User superior;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subordinate_id", nullable = false)
    private User subordinate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    public HierarchyLink(User superior, User subordinate, User createdBy) {
        this.superior = superior;
        this.subordinate = subordinate;
        this.createdBy = createdBy;
    }
}

