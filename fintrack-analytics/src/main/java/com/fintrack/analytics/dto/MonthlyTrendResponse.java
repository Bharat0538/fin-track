package com.fintrack.analytics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Builder
public class MonthlyTrendResponse {
    private String month;
    private BigDecimal income;
    private BigDecimal expense;
    private BigDecimal savings;
}
