package com.fintrack.analytics.service;

import com.fintrack.analytics.dto.CategoryBreakdownResponse;
import com.fintrack.analytics.dto.MonthlyTrendResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExpenseAnalyticsService {

    private final JdbcTemplate jdbcTemplate;

    public List<CategoryBreakdownResponse> getCategoryBreakdown(String userId, String monthStr) {
        YearMonth targetMonth = monthStr != null && !monthStr.isBlank() ? YearMonth.parse(monthStr) : YearMonth.now();

        // Mocks for now, this would aggregate from expense tables
        List<CategoryBreakdownResponse> list = new ArrayList<>();
        list.add(CategoryBreakdownResponse.builder()
                .category("Food & Dining")
                .amount(new BigDecimal("500.00"))
                .percentage(new BigDecimal("30.0"))
                .color("#FF5733")
                .build());
        return list;
    }

    public List<MonthlyTrendResponse> getMonthlyTrends(String userId, int months) {
        List<MonthlyTrendResponse> list = new ArrayList<>();
        YearMonth current = YearMonth.now();

        for (int i = 0; i < months; i++) {
            list.add(MonthlyTrendResponse.builder()
                    .month(current.minusMonths(i).toString())
                    .income(new BigDecimal("5000.00").subtract(BigDecimal.valueOf(i * 100)))
                    .expense(new BigDecimal("2500.00").add(BigDecimal.valueOf(i * 50)))
                    .savings(new BigDecimal("2500.00").subtract(BigDecimal.valueOf(i * 150)))
                    .build());
        }

        return list;
    }
}
