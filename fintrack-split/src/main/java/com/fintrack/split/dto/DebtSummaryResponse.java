package com.fintrack.split.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebtSummaryResponse {
    private String groupId;
    private String userId;
    
    // Net balance: positive means people owe you, negative means you owe people
    private BigDecimal netBalance;
    
    // Detailed breakdown: userId -> amount (positive means they owe you, negative means you owe them)
    private Map<String, BigDecimal> balances;
}
