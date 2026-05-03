package com.fintrack.savings.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavingsGoalRequest {
    @NotBlank(message = "Goal name is required")
    private String name;
    
    private String description;
    
    @NotNull(message = "Target amount is required")
    private BigDecimal targetAmount;
    
    private LocalDate targetDate;
    private String currency;
    private String icon;
    private String color;
    private BigDecimal monthlyTarget;
}
