package com.fintrack.savings.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContributionResponse {
    private String id;
    private String goalId;
    private BigDecimal amount;
    private String notes;
    private LocalDate contributionDate;
    private LocalDateTime createdAt;
}
