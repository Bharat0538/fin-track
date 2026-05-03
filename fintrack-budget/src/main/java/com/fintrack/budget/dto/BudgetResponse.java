package com.fintrack.budget.dto;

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
public class BudgetResponse {
    private String id;
    private String orgId;
    private String userId;
    private String departmentId;
    private String name;
    private String periodType;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal totalAmount;
    private BigDecimal totalActualAmount;
    private String currency;
    private String status;
    private LocalDateTime createdAt;
    private List<BudgetLineItemResponse> lineItems;
}
