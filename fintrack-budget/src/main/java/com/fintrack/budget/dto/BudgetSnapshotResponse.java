package com.fintrack.budget.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetSnapshotResponse {
    private String id;
    private String budgetId;
    private LocalDate snapshotDate;
    private BigDecimal totalSpent;
    private String byCategory; // JSON string
    private LocalDateTime createdAt;
}
