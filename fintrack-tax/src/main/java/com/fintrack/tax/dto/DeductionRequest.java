package com.fintrack.tax.dto;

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
public class DeductionRequest {
    @NotBlank(message = "Category is required")
    private String category;
    private String subCategory;
    
    @NotNull(message = "Amount is required")
    private BigDecimal amount;
    
    private String description;
    private String documentUrl;
    
    @NotNull(message = "Deduction date is required")
    private LocalDate deductionDate;
    
    private String sourceTxnId;
}
