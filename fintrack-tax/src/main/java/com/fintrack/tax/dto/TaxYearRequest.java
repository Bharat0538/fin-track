package com.fintrack.tax.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxYearRequest {
    @NotNull(message = "Year is required")
    private Integer year;
    private String country;
    private String filingStatus;
    private String notes;
}
