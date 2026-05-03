package com.fintrack.split.dto;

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
public class SplitExpenseResponse {
    private String id;
    private String groupId;
    private String paidBy;
    private BigDecimal amount;
    private String currency;
    private String description;
    private LocalDate expenseDate;
    private String splitType;
    private String receiptUrl;
    private LocalDateTime createdAt;
    private List<ExpenseShareResponse> shares;
}
