package com.fintrack.tax.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxYearResponse {
    private String id;
    private String userId;
    private String orgId;
    private Integer year;
    private String country;
    private String filingStatus;
    private String status;
    private String notes;
    private LocalDateTime createdAt;
}
