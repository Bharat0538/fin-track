package com.fintrack.expense.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseResponse {

    private String id;
    private String orgId;
    private String userId;
    private String policyId;
    private BigDecimal amount;
    private String currency;
    private String category;
    private String subCategory;
    private String merchant;
    private String description;
    private LocalDate expenseDate;
    private String receiptUrl;
    private String status;
    private Boolean reimbursable;
    private String projectCode;
    private String costCenter;
    private List<String> tags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

}
