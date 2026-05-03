package com.fintrack.budget.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetLineItemResponse {
    private String id;
    private String categoryId;
    private String category;
    private BigDecimal plannedAmount;
    private BigDecimal actualAmount;
    private BigDecimal variance;
    private BigDecimal variancePct;
    private BigDecimal alertThresholdPct;
    private String notes;
}
