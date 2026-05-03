package com.fintrack.tax.dto;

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
public class DeductionResponse {
    private String id;
    private String taxYearId;
    private String userId;
    private String category;
    private String subCategory;
    private BigDecimal amount;
    private String description;
    private String documentUrl;
    private LocalDate deductionDate;
    private Boolean isVerified;
    private String sourceTxnId;
    private LocalDateTime createdAt;
}
