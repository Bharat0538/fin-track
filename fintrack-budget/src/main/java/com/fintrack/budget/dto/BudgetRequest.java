package com.fintrack.budget.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetRequest {
    @NotBlank(message = "Budget name is required")
    private String name;

    private String departmentId;

    @NotBlank(message = "Period type is required (e.g. MONTHLY, QUARTERLY, ANNUAL)")
    private String periodType;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotNull(message = "Total amount is required")
    private BigDecimal totalAmount;

    private String currency;

    @NotEmpty(message = "Budget must have at least one line item")
    @Valid
    private List<BudgetLineItemRequest> lineItems;
}
