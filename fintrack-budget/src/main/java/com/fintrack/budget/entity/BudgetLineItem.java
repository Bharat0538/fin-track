package com.fintrack.budget.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.FetchType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "budget_line_items", schema = "budget")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetLineItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id", nullable = false)
    private Budget budget;

    @Column(name = "category_id")
    private String categoryId;

    @Column(name = "category", nullable = false)
    private String category;

    @Column(name = "planned_amount", nullable = false)
    private BigDecimal plannedAmount;

    @Column(name = "actual_amount")
    @Builder.Default
    private BigDecimal actualAmount = BigDecimal.ZERO;

    // Database generated columns — mapped as read-only in JPA
    @Column(name = "variance", insertable = false, updatable = false)
    private BigDecimal variance;

    @Column(name = "variance_pct", insertable = false, updatable = false)
    private BigDecimal variancePct;

    @Column(name = "alert_threshold_pct")
    @Builder.Default
    private BigDecimal alertThresholdPct = new BigDecimal("80.0");

    @Column(name = "notes")
    private String notes;
}
