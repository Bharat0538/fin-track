package com.fintrack.budget.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetLineItemRequest {
    private String categoryId;

    @NotBlank(message = "Category is required")
    private String category;

    @NotNull(message = "Planned amount is required")
    @PositiveOrZero(message = "Planned amount cannot be negative")
    private BigDecimal plannedAmount;

    private BigDecimal alertThresholdPct;
    private String notes;
}
