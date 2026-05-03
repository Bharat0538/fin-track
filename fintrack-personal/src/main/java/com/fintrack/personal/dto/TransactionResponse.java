package com.fintrack.personal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionResponse {
    private String id;
    private String userId;
    private String accountId;
    private String categoryId;
    
    // Denormalized fields for UI convenience
    private String accountName;
    private String categoryName;
    
    private BigDecimal amount;
    private String currency;
    private String type;
    private String merchant;
    private String description;
    private String notes;
    private LocalDate transactionDate;
    private Boolean isRecurring;
    private String receiptUrl;
    private List<String> tags;
    private Boolean isExcludedFromBudget;
    private String externalRef;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
