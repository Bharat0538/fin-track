package com.fintrack.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpendingAnalyticsResponse {
    private BigDecimal totalSpent;
    private BigDecimal recurringSpendTotal;
    private String highestCategory;
    private BigDecimal highestCategoryAmount;
    private String highestMerchant;
    private BigDecimal highestMerchantAmount;
    private List<SpendingByCategory> categoryBreakdown;
    private List<MonthlySpendPoint> monthlyTrend;
    private List<TopSpendItem> topExpenses;
    private List<RecurringSpendItem> recurringSpend;
}
