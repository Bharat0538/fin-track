package com.fintrack.personal.dto;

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
public class TransactionRequest {
    private String accountId;
    private String categoryId;
    
    @NotNull(message = "Amount is required")
    private BigDecimal amount;
    
    private String currency;
    
    @NotBlank(message = "Transaction type is required (INCOME, EXPENSE, TRANSFER)")
    private String type;
    
    private String merchant;
    private String description;
    private String notes;
    
    @NotNull(message = "Transaction date is required")
    private LocalDate transactionDate;
    
    private Boolean isRecurring;
    private String receiptUrl;
    private List<String> tags;
    private Boolean isExcludedFromBudget;
    private String externalRef;
}
