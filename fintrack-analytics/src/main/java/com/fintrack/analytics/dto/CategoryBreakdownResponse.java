package com.fintrack.analytics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Builder
public class CategoryBreakdownResponse {
    private String category;
    private BigDecimal amount;
    private BigDecimal percentage;
    private String color;
}
