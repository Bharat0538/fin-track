package com.fintrack.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BudgetDriftResponse {
    private UUID budgetId;
    private String budgetName;
    private LocalDate startDate;
    private LocalDate endDate;
    private List<DataPoint> dataPoints;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataPoint {
        private LocalDate date;
        private BigDecimal cumulativePlanned;
        private BigDecimal cumulativeActual;
        private BigDecimal variance;
    }
}
