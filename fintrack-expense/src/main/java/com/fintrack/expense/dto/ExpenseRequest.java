package com.fintrack.expense.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseRequest {

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be positive")
    private BigDecimal amount;

    private String currency; // default USD

    @NotBlank(message = "Category is required")
    private String category;

    private String subCategory;
    private String merchant;
    private String description;

    @NotNull(message = "Expense date is required")
    private LocalDate expenseDate;

    private String receiptUrl;
    private Boolean reimbursable;
    private String projectCode;
    private String costCenter;
    private List<String> tags;
}
