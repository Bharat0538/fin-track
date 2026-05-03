package com.fintrack.split.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SettlementRequest {
    @NotNull(message = "To User ID is required")
    private String toUser;
    
    @NotNull(message = "Amount is required")
    private BigDecimal amount;
    
    private String currency;
    private String notes;
}
