package com.fintrack.savings.dto;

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
public class ContributionRequest {
    
    @NotNull(message = "Amount is required for contribution")
    private BigDecimal amount;
    
    private String notes;
    
    @NotNull(message = "Contribution date is required")
    private LocalDate contributionDate;
}
