package com.fintrack.tax.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "tax_years", schema = "tax", 
       uniqueConstraints = {@UniqueConstraint(columnNames = {"user_id", "year"})})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxYear {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "org_id")
    private String orgId;

    @Column(name = "year", nullable = false)
    private Integer year;

    @Column(name = "country")
    @Builder.Default
    private String country = "US";

    @Column(name = "filing_status")
    private String filingStatus;

    @Column(name = "status")
    @Builder.Default
    private String status = "IN_PROGRESS";

    @Column(name = "notes")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
