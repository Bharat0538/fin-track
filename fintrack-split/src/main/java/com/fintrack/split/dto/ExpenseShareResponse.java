package com.fintrack.split.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExpenseShareResponse {
    private String id;
    private String userId;
    private BigDecimal amountOwed;
    private Boolean isSettled;
    private LocalDateTime settledAt;
}
