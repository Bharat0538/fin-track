package com.fintrack.cashflow.dto;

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
public class CashflowReportResponse {
    private List<TrendPoint> monthlyTrends;
    private BigDecimal totalInflow;
    private BigDecimal totalOutflow;
    private BigDecimal netCashflow;
}
