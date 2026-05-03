package com.fintrack.cashflow.service;

import com.fintrack.cashflow.dto.CashflowReportResponse;
import com.fintrack.cashflow.dto.TrendPoint;
import com.fintrack.cashflow.repository.CashFlowEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowService {

    private final CashFlowEntryRepository cashFlowEntryRepository;

    private LocalDate convertToLocalDate(Object dateObj) {
        if (dateObj == null) return null;
        if (dateObj instanceof java.sql.Date) return ((java.sql.Date) dateObj).toLocalDate();
        if (dateObj instanceof java.util.Date) return new java.sql.Date(((java.util.Date) dateObj).getTime()).toLocalDate();
        if (dateObj instanceof LocalDate) return (LocalDate) dateObj;
        return LocalDate.parse(dateObj.toString());
    }

    public CashflowReportResponse getTrends(String userId) {
        LocalDate thirtyDaysAgo = LocalDate.now().minusDays(30);
        
        // Use a TreeMap to keep dates sorted
        Map<LocalDate, TrendPoint> trendMap = new TreeMap<>();

        // Process aggregated cashflow trends
        List<Object[]> dailyTrends = cashFlowEntryRepository.getDailyCashflow(userId, thirtyDaysAgo);
        for (Object[] row : dailyTrends) {
            LocalDate date = convertToLocalDate(row[0]);
            BigDecimal inflow = (BigDecimal) row[1];
            BigDecimal outflow = (BigDecimal) row[2];
            
            trendMap.put(date, TrendPoint.builder()
                    .date(date)
                    .income(inflow != null ? inflow : BigDecimal.ZERO)
                    .expenses(outflow != null ? outflow : BigDecimal.ZERO)
                    .build());
        }

        List<TrendPoint> monthlyTrends = new ArrayList<>(trendMap.values());
        
        BigDecimal totalInflow = monthlyTrends.stream()
                .map(TrendPoint::getIncome)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal totalOutflow = monthlyTrends.stream()
                .map(TrendPoint::getExpenses)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal netCashflow = totalInflow.subtract(totalOutflow);

        return CashflowReportResponse.builder()
                .monthlyTrends(monthlyTrends)
                .totalInflow(totalInflow)
                .totalOutflow(totalOutflow)
                .netCashflow(netCashflow)
                .build();
    }
}
