package com.fintrack.subscription.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionResponse {
    private String id;
    private String userId;
    private String name;
    private String provider;
    private BigDecimal amount;
    private String currency;
    private String billingCycle;
    private LocalDate nextBillingDate;
    private String category;
    private String status;
    private Boolean autoDetected;
    private BigDecimal detectionConfidence;
    private List<UUID> sourceTxnIds;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
