package com.fintrack.budget.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.persistence.FetchType;

@Entity
@Table(name = "budget_daily_actuals", schema = "budget")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@IdClass(BudgetDailyActualId.class)
public class BudgetDailyActual {

    @Id
    @Column(name = "budget_id", nullable = false)
    private UUID budgetId;

    @Id
    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Id
    @Column(name = "category", nullable = false)
    private String category;

    @Column(name = "cumulative_actual", nullable = false)
    private BigDecimal cumulativeActual;

    @Column(name = "running_planned", nullable = false)
    private BigDecimal runningPlanned;

    // ManyToOne primarily for cascade operations if needed, but not strictly required
    // for this read-heavy drift table if managed explicitly.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id", insertable = false, updatable = false)
    private Budget budget;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
class BudgetDailyActualId implements Serializable {
    private UUID budgetId;
    private LocalDate date;
    private String category;
}
