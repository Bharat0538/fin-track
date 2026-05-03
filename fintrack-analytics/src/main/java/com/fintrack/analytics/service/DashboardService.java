package com.fintrack.analytics.service;

import com.fintrack.analytics.dto.IndividualDashboardResponse;
import com.fintrack.analytics.dto.OrgDashboardResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final JdbcTemplate jdbcTemplate;

    public IndividualDashboardResponse getIndividualDashboard(String userId, String monthStr) {
        YearMonth targetMonth = monthStr != null && !monthStr.isBlank() ? YearMonth.parse(monthStr) : YearMonth.now();

        // Mocks for now, real DB aggregations should be placed here
        return IndividualDashboardResponse.builder()
                .month(targetMonth.toString())
                .totalBalance(IndividualDashboardResponse.BalanceMetrics.builder()
                        .amount(new BigDecimal("15000.00"))
                        .currency("USD")
                        .change(new BigDecimal("500.00"))
                        .build())
                .income(IndividualDashboardResponse.TrendMetrics.builder()
                        .amount(new BigDecimal("5000.00"))
                        .changeVsLastMonth(new BigDecimal("2.5"))
                        .build())
                .expenses(IndividualDashboardResponse.TrendMetrics.builder()
                        .amount(new BigDecimal("2500.00"))
                        .changeVsLastMonth(new BigDecimal("-1.5"))
                        .build())
                .savingsRate(new BigDecimal("50.0"))
                .activeSubscriptions(IndividualDashboardResponse.ActiveSubscriptions.builder()
                        .count(3)
                        .monthlyTotal(new BigDecimal("45.00"))
                        .build())
                .topCategories(new ArrayList<>())
                .budgetSummary(IndividualDashboardResponse.BudgetSummary.builder()
                        .activeBudgets(1)
                        .onTrack(1)
                        .nearLimit(0)
                        .overBudget(0)
                        .build())
                .recentTransactions(new ArrayList<>())
                .build();
    }

    public OrgDashboardResponse getOrganizationDashboard(String orgId, String monthStr) {
        YearMonth targetMonth = monthStr != null && !monthStr.isBlank() ? YearMonth.parse(monthStr) : YearMonth.now();

        return OrgDashboardResponse.builder()
                .month(targetMonth.toString())
                .cashPosition(OrgDashboardResponse.CashPosition.builder()
                        .total(new BigDecimal("150000.00"))
                        .inflow(new BigDecimal("50000.00"))
                        .outflow(new BigDecimal("20000.00"))
                        .build())
                .pendingApprovals(OrgDashboardResponse.PendingApprovals.builder()
                        .count(5)
                        .totalAmount(new BigDecimal("1250.00"))
                        .oldestPendingDays(3)
                        .build())
                .outstandingInvoices(OrgDashboardResponse.OutstandingInvoices.builder()
                        .count(2)
                        .totalAmount(new BigDecimal("5000.00"))
                        .overdueCount(0)
                        .overdueAmount(BigDecimal.ZERO)
                        .build())
                .budgetsNearLimit(new ArrayList<>())
                .topExpenseCategories(new ArrayList<>())
                .recentExpenses(new ArrayList<>())
                .build();
    }
}
