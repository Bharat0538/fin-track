package com.fintrack.split.dto;

import jakarta.validation.constraints.NotBlank;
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
public class SplitExpenseRequest {
    @NotNull(message = "Amount is required")
    private BigDecimal amount;
    
    @NotBlank(message = "Description is required")
    private String description;
    
    @NotNull(message = "Expense date is required")
    private LocalDate expenseDate;
    
    private String currency;
    
    @Builder.Default
    private String splitType = "EQUAL";
    
    // User IDs to split with (including payer if applicable)
    private List<String> splitWith;
    
    private String receiptUrl;
}
