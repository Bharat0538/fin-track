package com.fintrack.analytics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class OrgDashboardResponse {
    private String month;
    private CashPosition cashPosition;
    private PendingApprovals pendingApprovals;
    private OutstandingInvoices outstandingInvoices;
    private List<BudgetNearLimit> budgetsNearLimit;
    private List<TopExpenseCategory> topExpenseCategories;
    private List<RecentExpense> recentExpenses;

    @Data @Builder public static class CashPosition {
        private BigDecimal total;
        private BigDecimal inflow;
        private BigDecimal outflow;
    }

    @Data @Builder public static class PendingApprovals {
        private int count;
        private BigDecimal totalAmount;
        private int oldestPendingDays;
    }

    @Data @Builder public static class OutstandingInvoices {
        private int count;
        private BigDecimal totalAmount;
        private int overdueCount;
        private BigDecimal overdueAmount;
    }

    @Data @Builder public static class BudgetNearLimit {
        private String budgetId;
        private String name;
        private BigDecimal utilizationPct;
        private String status;
    }

    @Data @Builder public static class TopExpenseCategory {
        private String category;
        private BigDecimal amount;
        private BigDecimal percentage;
    }

    @Data @Builder public static class RecentExpense {
        private String id;
        private BigDecimal amount;
        private String category;
        private String employee;
        private String status;
        private LocalDate date;
    }
}
