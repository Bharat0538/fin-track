package com.fintrack.analytics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class IndividualDashboardResponse {
    private String month;
    private BalanceMetrics totalBalance;
    private TrendMetrics income;
    private TrendMetrics expenses;
    private BigDecimal savingsRate;
    private ActiveSubscriptions activeSubscriptions;
    private List<TopCategory> topCategories;
    private BudgetSummary budgetSummary;
    private List<RecentTransaction> recentTransactions;

    @Data @Builder public static class BalanceMetrics {
        private BigDecimal amount;
        private String currency;
        private BigDecimal change;
    }

    @Data @Builder public static class TrendMetrics {
        private BigDecimal amount;
        private BigDecimal changeVsLastMonth;
    }

    @Data @Builder public static class ActiveSubscriptions {
        private int count;
        private BigDecimal monthlyTotal;
    }

    @Data @Builder public static class TopCategory {
        private String name;
        private BigDecimal amount;
        private BigDecimal percentage;
        private String icon;
        private String color;
    }

    @Data @Builder public static class BudgetSummary {
        private int activeBudgets;
        private int onTrack;
        private int nearLimit;
        private int overBudget;
    }

    @Data @Builder public static class RecentTransaction {
        private String id;
        private String merchant;
        private BigDecimal amount;
        private String category;
        private LocalDate date;
        private String type;
    }
}
